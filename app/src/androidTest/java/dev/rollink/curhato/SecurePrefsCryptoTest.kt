package dev.rollink.curhato

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.rollink.curhato.data.Crypto
import dev.rollink.curhato.data.SecurePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurePrefsCryptoTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun clearPreferences() {
        context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun androidKeystoreAesGcmRoundTripsAndRejectsTampering() {
        val token = "real-keystore-token-for-instrumentation"
        val sealed = Crypto.seal(token)

        assertFalse(sealed.contains(token))
        assertEquals(token, Crypto.open(sealed))

        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        val tampered = Base64.encodeToString(bytes, Base64.NO_WRAP)
        assertNull(Crypto.open(tampered))
    }

    @Test
    fun securePrefsPersistsOnlyEncryptedTokenAndLogoutRemovesIt() {
        val prefs = SecurePrefs(context)
        val token = "real-keystore-session-token"

        prefs.token = token
        val raw = context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE)
            .getString("token.v1", null)

        assertFalse(raw.isNullOrBlank())
        assertFalse(raw!!.contains(token))
        assertEquals(token, SecurePrefs(context).token)

        prefs.clearSession()
        assertNull(SecurePrefs(context).token)
    }
}
