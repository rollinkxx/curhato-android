package dev.rollink.curhato.data

import android.content.Context

/** Unsent composer text survives leaving the conversation. Attachments are never stored. */
object DraftStore {
    private const val PREFS = "curhato-drafts"
    private const val MAX_CHARS = 4000

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context, conversationId: String): String =
        prefs(context).getString(conversationId, null).orEmpty()

    fun save(context: Context, conversationId: String, text: String) {
        val editor = prefs(context).edit()
        val value = text.take(MAX_CHARS)
        if (value.isBlank()) editor.remove(conversationId) else editor.putString(conversationId, value)
        editor.apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
