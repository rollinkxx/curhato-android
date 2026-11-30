package dev.rollink.curhato.data

import kotlinx.coroutines.delay

class ConversationDataRepository(
    private val api: OpenHandsApi,
    private val cache: CacheStore,
) {
    suspend fun list(token: String, query: String? = null): ConversationPage {
        val page = api.listConversations(token, query)
        if (query.isNullOrBlank()) cache.saveConversations(page)
        return page
    }

    suspend fun conversation(token: String, id: String): Conversation? =
        api.conversation(token, id)

    /**
     * A conversation can outlive its sandbox. Sending must not depend on the UI
     * seeing a RUNNING sandbox, so wake it and wait for a usable state first.
     */
    suspend fun ensureSandboxReady(token: String, conversation: Conversation): Conversation {
        if (!needsSandboxWake(conversation.sandboxStatus)) return conversation
        val sandboxId = conversation.sandboxId ?: return conversation
        var current = conversation
        runCatching { api.sandboxAction(token, sandboxId, "resume") }
        repeat(20) {
            delay(1_500)
            current = api.conversation(token, current.id) ?: return current
            if (!needsSandboxWake(current.sandboxStatus)) return current
        }
        return current
    }

    suspend fun events(token: String, id: String, before: String? = null): EventPage {
        val page = api.events(token, id, before)
        cache.saveEvents(id, page)
        return page
    }

    suspend fun sendMessage(
        token: String,
        id: String,
        text: String,
        idempotencyKey: String? = null,
        images: List<String> = emptyList(),
    ): SendMessageResponse = api.sendMessage(token, id, text, idempotencyKey, images)

    suspend fun startTask(token: String, id: String): StartTask? = api.startTask(token, id)

    suspend fun startConversation(
        token: String,
        prompt: String,
        title: String?,
        repository: String?,
        branch: String?,
        model: String?,
        agentType: String,
    ): StartTask = api.startConversation(token, prompt, title, repository, branch, model, agentType)
}
