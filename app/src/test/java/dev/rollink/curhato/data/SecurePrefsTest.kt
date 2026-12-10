package dev.rollink.curhato.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SecurePrefsTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE)
    private val box = PrefixSecretBox()

    @Before
    fun clearPreferences() {
        store.edit().clear().commit()
    }

    @Test
    fun tokenIsStoredAsCiphertextAndRoundTripsThroughSecretBox() {
        val prefs = SecurePrefs(context, box)
        val token = "test-token-with-sufficient-length"

        prefs.token = token

        val stored = store.getString("token.v1", null)
        assertEquals("sealed:" + token, stored)
        assertFalse(stored == token)
        assertEquals(token, prefs.token)
    }

    @Test
    fun invalidOrTamperedCiphertextNeverReturnsAsToken() {
        val prefs = SecurePrefs(context, box)
        store.edit().putString("token.v1", "tampered:credential").commit()

        assertNull(prefs.token)
    }

    @Test
    fun clearSessionRemovesCredentialsAndPointersButPreservesPreferences() {
        val prefs = SecurePrefs(context, box)
        prefs.token = "test-token-with-sufficient-length"
        prefs.email = "qa@example.test"
        prefs.activeConversationId = "conversation-1"
        prefs.activeTitle = "Private conversation"
        prefs.lastNotifiedAt = 123456L
        prefs.backgroundEnabled = false
        prefs.baseUrl = "https://custom.example"

        prefs.clearSession()

        assertNull(prefs.token)
        assertNull(prefs.email)
        assertNull(prefs.activeConversationId)
        assertNull(prefs.activeTitle)
        assertEquals(0L, prefs.lastNotifiedAt)
        assertEquals(false, prefs.backgroundEnabled)
        assertEquals("https://custom.example", prefs.baseUrl)
        assertNull(store.getString("token.v1", null))
    }

    @Test
    fun legacyRuntimeCredentialsArePurgedOnConstruction() {
        store.edit()
            .putString("active_url", "https://legacy.example")
            .putString("active_key", "legacy-session-key")
            .commit()

        SecurePrefs(context, box)

        assertNull(store.getString("active_url", null))
        assertNull(store.getString("active_key", null))
    }
}

private class PrefixSecretBox : SecretBox {
    override fun seal(plain: String): String = "sealed:" + plain

    override fun open(sealed: String): String? =
        sealed.takeIf { it.startsWith("sealed:") }?.removePrefix("sealed:")
}
