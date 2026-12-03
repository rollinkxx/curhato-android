package dev.rollink.curhato.data

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretBox {
    fun seal(plain: String): String

    fun open(sealed: String): String?
}

/** AES-GCM key that never leaves the Android keystore. */
object Crypto : SecretBox {
    private const val ALIAS = "curhato.profile.v1"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val payload = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    override fun open(encoded: String): String? = runCatching {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
        String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
    }.getOrNull()

    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }
}

class SecurePrefs(
    context: Context,
    private val secretBox: SecretBox = Crypto,
) {
    private val prefs = context.applicationContext.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE)

    init {
        // Purge runtime credentials stored in plaintext by earlier builds.
        if (prefs.contains(LEGACY_ACTIVE_URL) || prefs.contains(LEGACY_ACTIVE_KEY)) {
            prefs.edit().remove(LEGACY_ACTIVE_URL).remove(LEGACY_ACTIVE_KEY).apply()
        }
    }

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)?.let { secretBox.open(it) }
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_TOKEN) else putString(KEY_TOKEN, secretBox.seal(value))
            }.apply()
        }

    var email: String?
        get() = prefs.getString(KEY_EMAIL, null)
        set(value) {
            prefs.edit().putString(KEY_EMAIL, value).apply()
        }

    var baseUrl: String
        get() = normalizeBaseUrl(prefs.getString(KEY_BASE, DEFAULT_BASE_URL).orEmpty()) ?: DEFAULT_BASE_URL
        set(value) {
            normalizeBaseUrl(value)?.let { prefs.edit().putString(KEY_BASE, it).apply() }
        }

    var lastRepo: String?
        get() = prefs.getString(KEY_REPO, null)
        set(value) {
            prefs.edit().putString(KEY_REPO, value).apply()
        }

    var lastModel: String?
        get() = prefs.getString(KEY_MODEL, null)
        set(value) {
            prefs.edit().putString(KEY_MODEL, value).apply()
        }
    var lastBranch: String?
        get() = prefs.getString(KEY_BRANCH, null)
        set(value) {
            prefs.edit().putString(KEY_BRANCH, value).apply()
        }

    var themeMode: String
        get() = prefs.getString(KEY_THEME, "SYSTEM") ?: "SYSTEM"
        set(value) {
            prefs.edit().putString(KEY_THEME, value).apply()
        }

    var defaultAgentType: String
        get() = prefs.getString(KEY_DEFAULT_MODE, "plan") ?: "plan"
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_MODE, value).apply()
        }

    var backgroundEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND, true)
        set(value) {
            prefs.edit().putBoolean(KEY_BACKGROUND, value).apply()
        }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HAPTICS, value).apply()
        }

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BIOMETRIC, value).apply()
        }

    var activeConversationId: String?
        get() = prefs.getString(KEY_ACTIVE_ID, null)
        set(value) = prefs.edit().putString(KEY_ACTIVE_ID, value).apply()

    var activeTitle: String?
        get() = prefs.getString(KEY_ACTIVE_TITLE, null)
        set(value) = prefs.edit().putString(KEY_ACTIVE_TITLE, value).apply()

    var lastNotifiedAt: Long
        get() = prefs.getLong(KEY_NOTIFY_CURSOR, 0L)
        set(value) = resetNotificationCursor(value)

    fun notificationCursor(): EventCursor = EventCursor(
        timestampMillis = prefs.getLong(KEY_NOTIFY_CURSOR, 0L),
        eventIdsAtTimestamp = prefs.getStringSet(KEY_NOTIFY_EVENT_IDS, emptySet()).orEmpty().toSet(),
    )

    /** Stores the timestamp and its tie-breaking IDs in one SharedPreferences transaction. */
    fun storeNotificationCursor(cursor: EventCursor) {
        synchronized(NOTIFICATION_CURSOR_LOCK) {
            val current = notificationCursor()
            writeNotificationCursor(mergeEventCursors(current, cursor))
        }
    }

    fun resetNotificationCursor(timestampMillis: Long) {
        synchronized(NOTIFICATION_CURSOR_LOCK) {
            writeNotificationCursor(EventCursor(timestampMillis))
        }
    }

    private fun writeNotificationCursor(cursor: EventCursor) {
        prefs.edit()
            .putLong(KEY_NOTIFY_CURSOR, cursor.timestampMillis)
            .putStringSet(KEY_NOTIFY_EVENT_IDS, cursor.eventIdsAtTimestamp.toSet())
            .apply()
    }

    fun setMode(conversationId: String, mode: String) {
        prefs.edit().putString(KEY_MODE_PREFIX + conversationId, mode).apply()
    }

    fun modeFor(conversationId: String): String? =
        prefs.getString(KEY_MODE_PREFIX + conversationId, null)

    fun allModes(): Map<String, String> =
        prefs.all.entries
            .filter { it.key.startsWith(KEY_MODE_PREFIX) && it.value is String }
            .associate { it.key.removePrefix(KEY_MODE_PREFIX) to it.value as String }

    fun clearActiveConversation() {
        prefs.edit()
            .remove(KEY_ACTIVE_ID)
            .remove(KEY_ACTIVE_TITLE)
            .apply()
    }

    /** Drops every credential and session pointer in one synchronous write; preferences stay. */
    @SuppressLint("ApplySharedPref")
    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_EMAIL)
            .remove(KEY_ACTIVE_ID)
            .remove(KEY_ACTIVE_TITLE)
            .remove(KEY_NOTIFY_CURSOR)
            .remove(KEY_NOTIFY_EVENT_IDS)
            .commit()
    }

    private companion object {
        val NOTIFICATION_CURSOR_LOCK = Any()
        const val DEFAULT_BASE_URL = "https://app.all-hands.dev"
        const val KEY_TOKEN = "token.v1"
        const val KEY_EMAIL = "email"
        const val KEY_BASE = "base_url"
        const val KEY_REPO = "last_repo"
        const val KEY_MODEL = "last_model"
        const val KEY_BRANCH = "last_branch"
        const val KEY_DEFAULT_MODE = "default_mode"
        const val KEY_THEME = "theme_mode"
        const val KEY_BACKGROUND = "background_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_BIOMETRIC = "biometric_enabled"
        const val KEY_ACTIVE_ID = "active_id"
        const val KEY_ACTIVE_TITLE = "active_title"
        const val KEY_NOTIFY_CURSOR = "notify_cursor"
        const val KEY_NOTIFY_EVENT_IDS = "notify_cursor_event_ids"
        const val KEY_MODE_PREFIX = "mode_"
        const val LEGACY_ACTIVE_URL = "active_url"
        const val LEGACY_ACTIVE_KEY = "active_key"
    }
}
