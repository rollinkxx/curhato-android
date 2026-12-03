package dev.rollink.curhato.data

import android.content.Context
import java.io.File
import java.security.MessageDigest

/** Small file cache so a cold start can show the last list and transcript before the network. */
class CacheStore(context: Context, private val userKey: String) {
    private val dir = File(context.applicationContext.filesDir, "curhato-cache")
    private val json = OpenHandsApi.defaultJson()
    private val userPrefix = "u-${digest(userKey)}-"

    fun saveConversations(page: ConversationPage) {
        runCatching {
            dir.mkdirs()
            file("conversations.json").writeText(json.encodeToString(ConversationPage.serializer(), page))
            enforceRetention()
        }
    }

    fun loadConversations(): ConversationPage? = load("conversations.json") {
        json.decodeFromString(ConversationPage.serializer(), it)
    }

    fun saveEvents(conversationId: String, page: EventPage) {
        runCatching {
            dir.mkdirs()
            val text = json.encodeToString(EventPage.serializer(), page)
            if (text.toByteArray(Charsets.UTF_8).size <= MAX_EVENT_BYTES) {
                file("events-${digest(conversationId)}.json").writeText(text)
                enforceRetention()
            }
        }
    }

    fun loadEvents(conversationId: String): EventPage? = load("events-${digest(conversationId)}.json") {
        json.decodeFromString(EventPage.serializer(), it)
    }

    /** Removes this user's cache only; other users share the same directory. */
    fun clear() {
        runCatching { userFiles().forEach { it.delete() } }
    }

    private inline fun <T> load(name: String, decode: (String) -> T): T? = try {
        enforceRetention()
        val target = file(name)
        if (!target.isFile || isExpired(target)) {
            target.delete()
            null
        } else {
            decode(target.readText()).also { enforceRetention() }
        }
    } catch (_: Exception) {
        runCatching { file(name).delete() }
        null
    }

    private fun file(name: String) = File(dir, "$userPrefix$name")

    private fun userFiles(): List<File> =
        dir.listFiles()?.filter { it.isFile && it.name.startsWith(userPrefix) }.orEmpty()

    private fun enforceRetention() {
        val now = System.currentTimeMillis()
        val files = userFiles()
        files.filter { isExpired(it, now) }.forEach { it.delete() }
        val retained = userFiles().sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
        var totalBytes = retained.sumOf { it.length() }
        var totalFiles = retained.size
        for (candidate in retained) {
            if (totalBytes <= MAX_USER_BYTES && totalFiles <= MAX_USER_FILES) break
            val length = candidate.length()
            if (candidate.delete()) {
                totalBytes -= length
                totalFiles--
            }
        }
    }

    private fun isExpired(file: File, now: Long = System.currentTimeMillis()): Boolean =
        now - file.lastModified() > MAX_AGE_MILLIS

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private companion object {
        const val MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000
        const val MAX_USER_BYTES = 20L * 1024 * 1024
        const val MAX_USER_FILES = 200
        const val MAX_EVENT_BYTES = 1_500_000
    }
}
