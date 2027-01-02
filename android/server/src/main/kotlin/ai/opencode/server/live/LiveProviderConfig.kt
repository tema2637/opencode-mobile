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
import ai.opencode.server.model.OpenCodeProviderProtocol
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
import kotlinx.serialization.json.JsonElement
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
    val providers = (root["providers"] as? JsonObject).orEmpty().toMutableMap()
    providers[provider.id] = providerEntry(existing = null, provider = provider, apiKey = provider.apiKey)
    val bytes = PRETTY_JSON.encodeToString(JsonObject.serializer(), root.withProviders(providers)).toByteArray(Charsets.UTF_8)
    writeConfigBytes(server, directory, bytes)
    waitForProvider(server, provider.id, present = true)
    OpenCodeReadCache.shared.forgetModelCatalogs(server.persistenceID)
}

internal suspend fun requestUpdateCustomProvider(server: OpenCodeServer, originalID: String, provider: OpenCodeNewProvider) {
    val directory = resolveConfigDirectory(server)
    val root = parseConfig(readConfigBytes(server, directory))
    val current = root["providers"] as? JsonObject
        ?: throw OpenCodeClientError(localized(R.string.server_error_provider_missing))
    val existing = current[originalID] as? JsonObject
        ?: throw OpenCodeClientError(localized(R.string.server_error_provider_missing))
    if (provider.id != originalID && existingProviderIDs(root).any { it.equals(provider.id, ignoreCase = true) && it != originalID }) {
        throw OpenCodeClientError(localized(R.string.server_error_provider_exists))
    }
    val storedKey = (existing["settings"] as? JsonObject)?.stringOrNull("apiKey")?.trim().orEmpty()
    val key = provider.apiKey.trim().ifEmpty { storedKey }
    if (key.isEmpty()) throw OpenCodeClientError(localized(R.string.server_error_provider_key_missing))
    val providers = LinkedHashMap<String, JsonElement>()
    for ((id, element) in current) {
        if (id == originalID) providers[provider.id] = providerEntry(existing, provider, key) else providers[id] = element
    }
    val bytes = PRETTY_JSON.encodeToString(JsonObject.serializer(), root.withProviders(providers)).toByteArray(Charsets.UTF_8)
    writeConfigBytes(server, directory, bytes)
    waitForProvider(server, provider.id, present = true)
    OpenCodeReadCache.shared.forgetModelCatalogs(server.persistenceID)
}

internal suspend fun requestDeleteCustomProvider(server: OpenCodeServer, providerID: String) {
    val directory = resolveConfigDirectory(server)
    val root = parseConfig(readConfigBytes(server, directory))
    val current = root["providers"] as? JsonObject
    if (current == null || providerID !in current) {
        throw OpenCodeClientError(localized(R.string.server_error_provider_missing))
    }
    val providers = current.toMutableMap()
    providers.remove(providerID)
    val bytes = PRETTY_JSON.encodeToString(JsonObject.serializer(), root.withProviders(providers)).toByteArray(Charsets.UTF_8)
    writeConfigBytes(server, directory, bytes)
    waitForProvider(server, providerID, present = false)
    OpenCodeReadCache.shared.forgetModelCatalogs(server.persistenceID)
}

internal suspend fun requestFetchProviderModels(server: OpenCodeServer, providerID: String?, baseURL: String, apiKey: String): List<OpenCodeAvailableProviderModel> {
    val base = baseURL.trim().trimEnd('/')
    val url = (base + "/models").toHttpUrlOrNull() ?: throw OpenCodeClientError(localized(R.string.server_error_invalid_url))
    if (!url.isHttps && !TransportSecurity.allowsInsecureHTTP(url.host.trim('[', ']'))) {
        throw OpenCodeClientError(localized(R.string.server_error_insecure_url))
    }
    val key = apiKey.trim().ifEmpty {
        if (providerID == null) throw OpenCodeClientError(localized(R.string.server_error_provider_models_unauthorized))
        storedProviderKey(server, providerID)
    }
    if (key.isEmpty() || key.any { it.code !in 0x21..0x7e }) {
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
            .header("Authorization", "Bearer $key")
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
        val settings = entry["settings"] as? JsonObject
        val packageName = entry.stringOrNull("package")
        val protocol = OpenCodeProviderProtocol.entries.firstOrNull { it.packageName == packageName } ?: OpenCodeProviderProtocol.ChatCompletions
        OpenCodeCustomProvider(
            id = id,
            name = name,
            models = listed,
            protocol = protocol,
            baseURL = settings?.stringOrNull("baseURL")?.trim().orEmpty(),
            hasAPIKey = settings?.stringOrNull("apiKey")?.trim().orEmpty().isNotEmpty(),
        )
    }
    val collator = standardCollator()
    return OpenCodeProviderConfig(
        providers = providers.sortedWith { a, b -> naturalCompare(a.name, b.name, collator) },
        existingIDs = existingProviderIDs(root),
    )
}

private fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.withProviders(providers: Map<String, JsonElement>): JsonObject {
    val updated = toMutableMap()
    updated["providers"] = JsonObject(providers)
    return JsonObject(updated)
}

private fun providerEntry(existing: JsonObject?, provider: OpenCodeNewProvider, apiKey: String): JsonObject {
    val entry: MutableMap<String, JsonElement> = existing?.toMutableMap() ?: LinkedHashMap()
    entry["name"] = JsonPrimitive(provider.name.ifBlank { provider.id })
    entry["package"] = JsonPrimitive(provider.protocol.packageName)
    val settings: MutableMap<String, JsonElement> = (existing?.get("settings") as? JsonObject).orEmpty().toMutableMap()
    settings["apiKey"] = JsonPrimitive(apiKey)
    settings["baseURL"] = JsonPrimitive(provider.baseURL)
    entry["settings"] = JsonObject(settings)
    val existingModels = existing?.get("models") as? JsonObject
    val models = LinkedHashMap<String, JsonElement>()
    for (model in provider.models) {
        val old = existingModels?.get(model.id) as? JsonObject
        val built: MutableMap<String, JsonElement> = old?.toMutableMap() ?: LinkedHashMap()
        built["name"] = JsonPrimitive(model.name.ifBlank { model.id })
        if (old == null) {
            built["capabilities"] = buildJsonObject {
                put("input", buildJsonArray { add(JsonPrimitive("text")) })
                put("output", buildJsonArray { add(JsonPrimitive("text")) })
                put("tools", JsonPrimitive(true))
            }
        }
        models[model.id] = JsonObject(built)
    }
    entry["models"] = JsonObject(models)
    return JsonObject(entry)
}

private suspend fun storedProviderKey(server: OpenCodeServer, providerID: String): String {
    val directory = resolveConfigDirectory(server)
    val root = parseConfig(readConfigBytes(server, directory))
    val entry = (root["providers"] as? JsonObject)?.get(providerID) as? JsonObject
        ?: throw OpenCodeClientError(localized(R.string.server_error_provider_missing))
    return ((entry["settings"] as? JsonObject)?.stringOrNull("apiKey") ?: "").trim().ifEmpty {
        throw OpenCodeClientError(localized(R.string.server_error_provider_key_missing))
    }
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

private suspend fun waitForProvider(server: OpenCodeServer, providerID: String, present: Boolean) {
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
            if (providers.any { it.id == providerID } == present) return
        } catch (_: OpenCodeClientError) {
        }
    }
    AppLog.network.notice(if (present) "custom provider saved but not listed yet" else "custom provider deleted but still listed")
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
