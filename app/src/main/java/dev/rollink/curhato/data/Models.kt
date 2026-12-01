package dev.rollink.curhato.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class UserMe(
    val id: String? = null,
    val email: String? = null,
)

@Serializable
data class TokenUsage(
    val model: String? = null,
    @SerialName("prompt_tokens") val promptTokens: Long = 0,
    @SerialName("completion_tokens") val completionTokens: Long = 0,
    @SerialName("cache_read_tokens") val cacheReadTokens: Long = 0,
    @SerialName("cache_write_tokens") val cacheWriteTokens: Long = 0,
    @SerialName("reasoning_tokens") val reasoningTokens: Long = 0,
    @SerialName("context_window") val contextWindow: Long = 0,
    @SerialName("per_turn_token") val perTurnToken: Long = 0,
)

@Serializable
data class Metrics(
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("accumulated_cost") val accumulatedCost: Double = 0.0,
    @SerialName("max_budget_per_task") val maxBudgetPerTask: Double? = null,
    @SerialName("accumulated_token_usage") val tokenUsage: TokenUsage? = null,
)

@Serializable
data class ConversationRepository(
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("git_provider") val gitProvider: String? = null,
    val branch: String? = null,
)

@Serializable
data class Conversation(
    val id: String,
    @SerialName("sandbox_id") val sandboxId: String? = null,
    @SerialName("sandbox_status") val sandboxStatus: String? = null,
    @SerialName("execution_status") val executionStatus: String? = null,
    @SerialName("conversation_url") val conversationUrl: String? = null,
    @SerialName("session_api_key") val sessionApiKey: String? = null,
    val title: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("selected_repository") val selectedRepository: String? = null,
    @SerialName("selected_branch") val selectedBranch: String? = null,
    @SerialName("git_provider") val gitProvider: String? = null,
    @SerialName("llm_model") val llmModel: String? = null,
    @SerialName("agent_kind") val agentKind: String? = null,
    @SerialName("pr_number") val prNumbers: List<Int> = emptyList(),
    val metrics: Metrics? = null,
    @SerialName("public") val isPublic: Boolean? = null,
    val tags: Map<String, String>? = null,
    val repositories: List<ConversationRepository> = emptyList(),
)

@Serializable
data class ConversationPage(
    val items: List<Conversation> = emptyList(),
    @SerialName("next_page_id") val nextPageId: String? = null,
)

@Serializable
data class StartTask(
    val id: String,
    val status: String,
    val detail: String? = null,
    @SerialName("app_conversation_id") val appConversationId: String? = null,
    @SerialName("sandbox_id") val sandboxId: String? = null,
    @SerialName("agent_server_url") val agentServerUrl: String? = null,
)

@Serializable
data class Repository(
    val id: String? = null,
    @SerialName("full_name") val fullName: String,
    @SerialName("git_provider") val gitProvider: String? = null,
    @SerialName("is_public") val isPublic: Boolean? = null,
    @SerialName("main_branch") val mainBranch: String? = null,
)

@Serializable
data class RepositoryPage(
    val items: List<Repository> = emptyList(),
    @SerialName("next_page_id") val nextPageId: String? = null,
)

@Serializable
data class Branch(
    val name: String,
    val commitSha: String? = null,
    val protected: Boolean = false,
    @SerialName("last_push_date") val lastPushDate: String? = null,
)

@Serializable
data class BranchPage(
    val items: List<Branch> = emptyList(),
    @SerialName("next_page_id") val nextPageId: String? = null,
)

@Serializable
data class LlmModel(
    val provider: String? = null,
    val name: String,
    val verified: Boolean = false,
    val free: Boolean = false,
    val default: Boolean = false,
    val hidden: Boolean = false,
) {
    val id: String get() = if (provider.isNullOrBlank()) name else "$provider/$name"
}

@Serializable
data class LlmModelPage(
    val items: List<LlmModel> = emptyList(),
    @SerialName("next_page_id") val nextPageId: String? = null,
)

@Serializable
data class EventPage(
    val items: List<JsonObject> = emptyList(),
    @SerialName("next_page_id") val nextPageId: String? = null,
)

@Serializable
sealed interface ContentPart

@Serializable
@SerialName("text")
data class TextPart(val text: String) : ContentPart

@Serializable
@SerialName("image")
data class ImagePart(@SerialName("image_urls") val imageUrls: List<String>) : ContentPart

@Serializable
data class InitialMessage(
    val role: String = "user",
    val content: List<ContentPart>,
    val run: Boolean = true,
)

@Serializable
data class StartConversationBody(
    @SerialName("initial_message") val initialMessage: InitialMessage,
    val title: String? = null,
    @SerialName("selected_repository") val selectedRepository: String? = null,
    @SerialName("selected_branch") val selectedBranch: String? = null,
    @SerialName("git_provider") val gitProvider: String? = null,
    @SerialName("llm_model") val llmModel: String? = null,
    @SerialName("agent_type") val agentType: String = "default",
    val tags: Map<String, String> = mapOf("source" to "curhato-android"),
)

@Serializable
data class SendMessageBody(
    val role: String = "user",
    val content: List<ContentPart>,
    val run: Boolean = true,
)

@Serializable
data class SendMessageResponse(
    val success: Boolean = false,
    @SerialName("sandbox_status") val sandboxStatus: String? = null,
    val message: String? = null,
)

@Serializable
data class GitChange(
    val status: String? = null,
    val path: String? = null,
)

@Serializable
data class UpdateConversationBody(
    val title: String? = null,
    @SerialName("public") val isPublic: Boolean? = null,
)

class ApiException(
    val status: Int,
    val detail: String,
) : Exception(detail) {
    val isUnauthorized: Boolean get() = status == 401 || status == 403
}
