package dev.rollink.curhato

import dev.rollink.curhato.data.normalizeBaseUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
