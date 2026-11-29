package dev.rollink.curhato.data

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
