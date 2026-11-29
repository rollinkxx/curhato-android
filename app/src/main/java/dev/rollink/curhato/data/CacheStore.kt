package dev.rollink.curhato.data

import android.content.Context
import java.io.File

/** Small file cache so a cold start can show the last list and transcript before the network. */
class CacheStore(context: Context, private val userKey: String) {
    private val dir = File(context.applicationContext.filesDir, "curhato-cache")
    private val json = OpenHandsApi.defaultJson()

    fun saveConversations(page: ConversationPage) {
        runCatching {
            dir.mkdirs()
            file("conversations.json").writeText(json.encodeToString(ConversationPage.serializer(), page))
        }
    }

    fun loadConversations(): ConversationPage? = runCatching {
        json.decodeFromString(ConversationPage.serializer(), file("conversations.json").readText())
    }.getOrNull()

    fun saveEvents(conversationId: String, page: EventPage) {
        runCatching {
            dir.mkdirs()
            val text = json.encodeToString(EventPage.serializer(), page)
            if (text.length <= 1_500_000) file("events-${safe(conversationId)}.json").writeText(text)
        }
    }

    fun loadEvents(conversationId: String): EventPage? = runCatching {
        json.decodeFromString(EventPage.serializer(), file("events-${safe(conversationId)}.json").readText())
    }.getOrNull()

    fun clear() {
        runCatching { dir.deleteRecursively() }
    }

    private fun file(name: String) = File(dir, "${safe(userKey)}-$name")

    private fun safe(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "default" }
}
