package dev.rollink.curhato

import dev.rollink.curhato.util.redactHeaders
import dev.rollink.curhato.util.redactToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactTest {
    @Test
    fun `known token is replaced`() {
        val token = "vcp_abcdefghijklmnop"
        val text = "Authorization: Bearer $token\nbody"
        val redacted = redactToken(text, token)
        assertFalse(redacted.contains(token))
        assertTrue(redacted.contains("***"))
    }

    @Test
    fun `bearer and key pairs are redacted without a token value`() {
        val redacted = redactToken("Authorization: Bearer abc.def\napi_key=secret123", null)
        assertFalse(redacted.contains("abc.def"))
        assertFalse(redacted.contains("secret123"))
    }

    @Test
    fun `sensitive headers are masked`() {
        val headers = redactHeaders(
            mapOf("Authorization" to "Bearer x", "X-Session-API-Key" to "y", "Accept" to "application/json"),
        )
        assertEquals("***", headers["Authorization"])
        assertEquals("***", headers["X-Session-API-Key"])
        assertEquals("application/json", headers["Accept"])
    }
}
