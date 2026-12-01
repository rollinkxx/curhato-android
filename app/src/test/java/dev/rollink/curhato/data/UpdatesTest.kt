package dev.rollink.curhato.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test
    fun `newer version wins and equal is not newer`() {
        assertTrue(Updates.isNewer("0.7.5", "0.7.4"))
        assertFalse(Updates.isNewer("0.7.4", "0.7.4"))
        assertFalse(Updates.isNewer("0.6.9", "0.7.0"))
    }

    @Test
    fun `numeric compare handles double digits`() {
        assertTrue(Updates.isNewer("0.7.10", "0.7.9"))
        assertFalse(Updates.isNewer("0.7.9", "0.7.10"))
        assertTrue(Updates.isNewer("v1.0.0", "0.9.9"))
    }

    @Test
    fun `checksum line is parsed and junk is rejected`() {
        val hash = "a".repeat(64)
        assertEquals(hash, Updates.parseSha256("$hash  curhato-0.7.5.apk"))
        assertNull(Updates.parseSha256("bukan hash"))
        assertNull(Updates.parseSha256(""))
    }
}
