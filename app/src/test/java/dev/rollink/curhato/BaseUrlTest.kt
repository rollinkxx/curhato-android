package dev.rollink.curhato

import dev.rollink.curhato.data.normalizeBaseUrl
import dev.rollink.curhato.data.sameOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaseUrlTest {
    @Test
    fun `https urls are normalized`() {
        assertEquals("https://app.all-hands.dev", normalizeBaseUrl(" https://app.all-hands.dev/ "))
    }

    @Test
    fun `cleartext and hostless urls are rejected`() {
        assertNull(normalizeBaseUrl("http://app.all-hands.dev"))
        assertNull(normalizeBaseUrl("https://"))
        assertNull(normalizeBaseUrl("https:///path"))
    }

    @Test
    fun `origin comparison ignores paths but not hosts or schemes`() {
        assertTrue(sameOrigin("https://host/api/v1", "https://host/api/conversations/abc"))
        assertTrue(sameOrigin("https://host:443", "https://host/sockets/session/abc"))
        assertFalse(sameOrigin("https://host", "https://evil.example/api/conversations/abc"))
        assertFalse(sameOrigin("https://host", "http://host/api/conversations/abc"))
        assertFalse(sameOrigin("https://host", "https://host:8443/api/conversations/abc"))
        assertFalse(sameOrigin("https://host", "not a url"))
    }
}
