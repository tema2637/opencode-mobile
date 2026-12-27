package ai.opencode.server.live

import ai.opencode.core.dependencies.Clock
import ai.opencode.core.dependencies.dependency
import ai.opencode.core.log.AppLog
import ai.opencode.core.strings.localized
import ai.opencode.server.OpenCodeClientError
import ai.opencode.server.OpenCodeServer
import ai.opencode.server.OpenCodeTransport
import ai.opencode.server.R
import ai.opencode.server.ServerLinkClient
import ai.opencode.server.TransportSecurity
import ai.opencode.server.internal.WireJson
import ai.opencode.server.model.OpenCodeAvailableProviderModel
import ai.opencode.server.model.OpenCodeCustomProvider
import ai.opencode.server.model.OpenCodeCustomProviderModel
import ai.opencode.server.model.OpenCodeNewProvider
import ai.opencode.server.model.OpenCodeProviderConfig
import ai.opencode.server.retry.NetworkRetry
import ai.opencode.server.retry.RequestIdempotency
import ai.opencode.server.retry.RetryPolicy
import ai.opencode.server.retry.ServerContact
import ai.opencode.server.retry.TransportFailure
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val CONFIG_FILE_NAME = "opencode.json"
private const val CONFIG_POLL_ATTEMPTS = 12
private val CONFIG_POLL_INTERVAL = 300.milliseconds
private val OCTET_STREAM = "application/octet-stream".toMediaType()
@OptIn(ExperimentalSerializationApi::class)
private val PRETTY_JSON = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
}

internal suspend fun requestCustomProviderConfig(server: OpenCodeServer): OpenCodeProviderConfig {
    val directory = resolveConfigDirectory(server)
    return configFrom(parseConfig(readConfigBytes(server, directory)))
}

internal suspend fun requestCreateCustomProvider(server: OpenCodeServer, provider: OpenCodeNewProvider) {
    val directory = resolveConfigDirectory(server)
    val root = parseConfig(readConfigBytes(server, directory))
    if (provider.id in existingProviderIDs(root)) throw OpenCodeClientError(localized(R.string.server_error_provider_exists))
    val bytes = PRETTY_JSON.encodeToString(JsonObject.serializer(), withProvider(root, provider)).toByteArray(Charsets.UTF_8)
    writeConfigBytes(server, directory, bytes)
    waitForProvider(server, provider.id)
    OpenCodeReadCache.shared.forgetModelCatalogs(server.persistenceID)
}

internal suspend fun requestFetchProviderModels(baseURL: String, apiKey: String): List<OpenCodeAvailableProviderModel> {
    val base = baseURL.trim().trimEnd('/')
    val url = (base + "/models").toHttpUrlOrNull() ?: throw OpenCodeClientError(localized(R.string.server_error_invalid_url))
    if (!url.isHttps && !TransportSecurity.allowsInsecureHTTP(url.host.trim('[', ']'))) {
        throw OpenCodeClientError(localized(R.string.server_error_insecure_url))
    }
    if (apiKey.isEmpty() || apiKey.any { it.code !in 0x21..0x7e }) {
        throw OpenCodeClientError(localized(R.string.server_error_provider_models_unauthorized))
    }
    val client = dependency(OpenCodeTransport).media
    return NetworkRetry.run(
        idempotency = RequestIdempotency.Idempotent,
        label = "GET provider models",
    ) {
        val builder = Request.Builder().url(url)
            .get()
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $apiKey")
        val response = try {
            client.withTimeout(20.seconds).newCall(builder.build()).awaitResponse()
        } catch (error: IOException) {
            val failure = TransportFailure.of(error)
            if (currentCoroutineContext().isActive) AppLog.network.notice { "GET provider models: ${logDescription(error)}" }
            throw transportError(error, failure)
        }
        if (response.code !in 200..299) {
            AppLog.network.notice { "GET provider models: HTTP ${response.code}" }
            val message = when (response.code) {
                401, 403 -> localized(R.string.server_error_provider_models_unauthorized)
                else -> localized(R.string.server_error_http_status, response.code)
            }
            throw OpenCodeClientError(
                message,
                statusCode = response.code,
                retryAfter = OpenCodeClientError.retryAfter(response.headers["Retry-After"]),
            )
        }
        parseAvailableModels(response.body)
    }
}

private suspend fun resolveConfigDirectory(server: OpenCodeServer): String {
    val entries = try {
        request<List<ConfigEntryPayload>>("/api/config", timeout = 20.seconds, server = server)
    } catch (error: OpenCodeClientError) {
        if (error.statusCode == 404) {
            throw OpenCodeClientError(localized(R.string.server_error_custom_provider_unsupported), statusCode = 404, isUnsupported = true)
        }
        throw error
    }
    return configDirectory(entries)
        ?: throw OpenCodeClientError(localized(R.string.server_error_custom_provider_unsupported), isUnsupported = true)
}

internal fun configDirectory(entries: List<ConfigEntryPayload>): String? {
    fun fileName(path: String): String = path.trimEnd('/', '\\').substringAfterLast('\\').substringAfterLast('/')
    fun parent(path: String): String? {
        val trimmed = path.trimEnd('/', '\\')
        val cut = trimmed.lastIndexOfAny(charArrayOf('/', '\\'))
        if (cut < 0) return null
        return normalizeDirectory(trimmed.substring(0, cut + 1))
    }
    for (entry in entries) {
        if (entry.type != "document") continue
        val path = entry.path ?: continue
        if (fileName(path).equals(CONFIG_FILE_NAME, ignoreCase = true)) parent(path)?.let { return it }
    }
    for (entry in entries) {
        if (entry.type != "directory") continue
        val path = entry.path ?: continue
        if (fileName(path).equals("opencode", ignoreCase = true)) return normalizeDirectory(path)
    }
    return null
}

private fun normalizeDirectory(path: String): String {
    val trimmed = path.trimEnd('/', '\\')
    return when {
        trimmed.isEmpty() -> path.take(1)
        trimmed.length == 2 && trimmed[1] == ':' -> "$trimmed\\"
        else -> trimmed
    }
}

private suspend fun readConfigBytes(server: OpenCodeServer, directory: String): ByteArray? {
    val contact = server.persistenceID
    val link = dependency(ServerLinkClient)
    val transport = dependency(OpenCodeTransport)
    return NetworkRetry.run<ByteArray?>(
        idempotency = RequestIdempotency.Idempotent,
        label = "GET /api/fs/read/opencode.json",
        reachable = { ServerContact.shared.next(contact) },
    ) {
        val target = link.route(server)
        val url = target.endpoint("/api/fs/read/$CONFIG_FILE_NAME", locationQuery(directory))
            ?: throw OpenCodeClientError(localized(R.string.server_error_invalid_url))
        val builder = Request.Builder().url(url)
            .get()
            .header("Accept", "application/octet-stream")
        target.authorize(builder)
        val correlation = NetworkRetry.correlation.current() ?: NetworkRetry.Correlation()
        correlation.identify(builder, UUID.randomUUID().toString().uppercase())
        applyCapabilities(builder)
        val response = try {
            transport.request.withTimeout(20.seconds).newCall(builder.build()).awaitResponse()
        } catch (error: IOException) {
            if (currentCoroutineContext().isActive) AppLog.network.notice { "GET /api/fs/read/opencode.json: ${logDescription(error)}" }
            throw transportError(error, TransportFailure.of(error))
        }
        if (response.code == 404) {
            link.noteAnswer(contact)
            ServerContact.shared.heard(contact, response.url)
            null
        } else {
            if (response.code !in 200..299) {
                AppLog.network.notice { "GET /api/fs/read/opencode.json: HTTP ${response.code}" }
                throw statusError(response.code, response.headers["Retry-After"])
            }
            link.noteAnswer(contact)
            ServerContact.shared.heard(contact, response.url)
            response.body
        }
    }
}

private fun parseConfig(bytes: ByteArray?): JsonObject {
    if (bytes == null || bytes.isEmpty()) return JsonObject(emptyMap())
    return try {
        val text = bytes.decodeToString().removePrefix("\uFEFF").trim()
        if (text.isEmpty()) JsonObject(emptyMap()) else WireJson.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException()
    } catch (_: Exception) {
        throw OpenCodeClientError(localized(R.string.server_error_provider_config_invalid))
    }
}

private fun existingProviderIDs(root: JsonObject): Set<String> {
    val ids = LinkedHashSet<String>()
    (root["providers"] as? JsonObject)?.keys?.let { ids.addAll(it) }
    (root["provider"] as? JsonObject)?.keys?.let { ids.addAll(it) }
    return ids
}

private fun configFrom(root: JsonObject): OpenCodeProviderConfig {
    val providers = (root["providers"] as? JsonObject).orEmpty().mapNotNull { (id, element) ->
        val entry = element as? JsonObject ?: return@mapNotNull null
        val models = entry["models"] as? JsonObject ?: return@mapNotNull null
        if (models.isEmpty()) return@mapNotNull null
        val name = entry.stringOrNull("name")?.trim().orEmpty().ifEmpty { id }
        val listed = models.map { (modelID, modelElement) ->
            val modelName = (modelElement as? JsonObject)?.stringOrNull("name")?.trim().orEmpty().ifEmpty { modelID }
            OpenCodeCustomProviderModel(modelID, modelName)
        }
        OpenCodeCustomProvider(id, name, listed)
    }
    val collator = standardCollator()
    return OpenCodeProviderConfig(
        providers = providers.sortedWith { a, b -> naturalCompare(a.name, b.name, collator) },
        existingIDs = existingProviderIDs(root),
    )
}

private fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun withProvider(root: JsonObject, provider: OpenCodeNewProvider): JsonObject {
    val providers = (root["providers"] as? JsonObject).orEmpty().toMutableMap()
    providers[provider.id] = buildJsonObject {
        put("name", provider.name.ifBlank { provider.id })
        put("package", provider.protocol.packageName)
        put("settings", buildJsonObject {
            put("apiKey", provider.apiKey)
            put("baseURL", provider.baseURL)
        })
        put("models", buildJsonObject {
            for (model in provider.models) {
                put(model.id, buildJsonObject {
                    put("name", model.name.ifBlank { model.id })
                    put("capabilities", buildJsonObject {
                        put("input", buildJsonArray { add(JsonPrimitive("text")) })
                        put("output", buildJsonArray { add(JsonPrimitive("text")) })
                        put("tools", JsonPrimitive(true))
                    })
                })
            }
        })
    }
    val updated = root.toMutableMap()
    updated["providers"] = JsonObject(providers)
    return JsonObject(updated)
}

private suspend fun writeConfigBytes(server: OpenCodeServer, directory: String, bytes: ByteArray) {
    val query = locationQuery(directory) + listOf("path" to CONFIG_FILE_NAME)
    if (server.endpoint("/api/experimental/fs/write", query) == null) {
        throw OpenCodeClientError(localized(R.string.server_error_invalid_url))
    }
    val contact = server.persistenceID
    val link = dependency(ServerLinkClient)
    NetworkRetry.run(
        idempotency = RequestIdempotency.Idempotent,
        label = "POST /api/experimental/fs/write",
        reachable = { ServerContact.shared.next(contact) },
    ) {
        val target = link.route(server)
        val url = target.endpoint("/api/experimental/fs/write", query)
            ?: throw OpenCodeClientError(localized(R.string.server_error_invalid_url))
        val sentAt = dependency(Clock).now()
        try {
            val builder = Request.Builder().url(url)
                .post(bytes.toRequestBody(OCTET_STREAM))
                .header("Accept", "application/json")
            target.authorize(builder)
            val correlation = NetworkRetry.correlation.current() ?: NetworkRetry.Correlation()
            correlation.identify(builder, UUID.randomUUID().toString().uppercase())
            applyCapabilities(builder)
            val response = try {
                dependency(OpenCodeTransport).request.withTimeout(60.seconds).newCall(builder.build()).awaitResponse()
            } catch (error: IOException) {
                val failure = TransportFailure.of(error)
                if (currentCoroutineContext().isActive) {
                    AppLog.network.notice { "POST /api/experimental/fs/write: ${logDescription(error)} → ${failure?.rawValue ?: "not retryable"}" }
                }
                throw transportError(error, failure)
            }
            if (response.code == 404) {
                throw OpenCodeClientError(localized(R.string.server_error_custom_provider_unsupported), statusCode = 404, isUnsupported = true)
            }
            if (response.code !in 200..299) {
                AppLog.network.notice { "POST /api/experimental/fs/write: HTTP ${response.code}" }
                throw statusError(response.code, response.headers["Retry-After"])
            }
            decodedAs<DataPayload<WrittenFilePayload>>(response.body)
            link.noteAnswer(contact)
            ServerContact.shared.heard(contact, response.url)
        } catch (error: OpenCodeClientError) {
            val transport = error.transport
            if (transport == TransportFailure.NotSent) {
                link.invalidate(server, target.url)
            } else if (transport != null) {
                link.requestFailed(server, target.url, sentAt)
            }
            throw error
        }
    }
}

private suspend fun waitForProvider(server: OpenCodeServer, providerID: String) {
    val clock = dependency(Clock)
    for (attempt in 0 until CONFIG_POLL_ATTEMPTS) {
        if (attempt > 0) clock.sleep(CONFIG_POLL_INTERVAL)
        try {
            val providers = request<DataPayload<List<ProviderInfoPayload>>>(
                "/api/provider",
                timeout = 5.seconds,
                retry = RetryPolicy.once,
                server = server,
            ).data
            if (providers.any { it.id == providerID }) return
        } catch (_: OpenCodeClientError) {
        }
    }
    AppLog.network.notice("custom provider saved but not listed yet")
}

private fun parseAvailableModels(body: ByteArray): List<OpenCodeAvailableProviderModel> {
    val element = try {
        WireJson.parseToJsonElement(body.decodeToString())
    } catch (_: Exception) {
        null
    } ?: throw OpenCodeClientError(localized(R.string.server_error_provider_models_invalid))
    val array = when (element) {
        is JsonArray -> element
        is JsonObject -> (element["data"] as? JsonArray) ?: (element["models"] as? JsonArray)
        else -> null
    } ?: throw OpenCodeClientError(localized(R.string.server_error_provider_models_invalid))
    val seen = LinkedHashSet<String>()
    val models = mutableListOf<OpenCodeAvailableProviderModel>()
    for (item in array) {
        val id = when (item) {
            is JsonPrimitive -> item.takeIf { it.isString }?.content?.trim().orEmpty()
            is JsonObject -> item.stringOrNull("id")?.trim().orEmpty()
            else -> ""
        }
        if (id.isEmpty() || !seen.add(id)) continue
        val rawName = (item as? JsonObject)?.stringOrNull("name")?.trim().orEmpty()
        val fallbackName = (item as? JsonObject)?.stringOrNull("display_name")?.trim().orEmpty()
        models += OpenCodeAvailableProviderModel(id, rawName.ifEmpty { fallbackName }.ifEmpty { id })
    }
    return models
}
