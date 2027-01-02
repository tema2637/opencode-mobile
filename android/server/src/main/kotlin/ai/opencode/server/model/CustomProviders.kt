package ai.opencode.server.model

enum class OpenCodeProviderProtocol(val packageName: String) {
    ChatCompletions("@opencode/ai/providers/openai-compatible"),
    Responses("@opencode/ai/providers/openai-compatible/responses"),
}

data class OpenCodeCustomProviderModel(val id: String, val name: String)

data class OpenCodeCustomProvider(
    val id: String,
    val name: String,
    val models: List<OpenCodeCustomProviderModel>,
    val protocol: OpenCodeProviderProtocol = OpenCodeProviderProtocol.ChatCompletions,
    val baseURL: String = "",
    val hasAPIKey: Boolean = false,
)

data class OpenCodeProviderConfig(
    val providers: List<OpenCodeCustomProvider>,
    val existingIDs: Set<String>,
)

data class OpenCodeNewProviderModel(val id: String, val name: String)

data class OpenCodeNewProvider(
    val id: String,
    val name: String,
    val protocol: OpenCodeProviderProtocol,
    val baseURL: String,
    val apiKey: String,
    val models: List<OpenCodeNewProviderModel>,
)

data class OpenCodeAvailableProviderModel(val id: String, val name: String)
