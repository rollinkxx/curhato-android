package dev.rollink.curhato

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityConversationIdTest {
    @Test
    fun `accepts bounded opaque conversation identifiers`() {
        assertTrue(isValidConversationId("abc-123_X"))
        assertTrue(isValidConversationId("a".repeat(128)))
    }

    @Test
    fun `rejects empty oversized and path or query injection`() {
        assertFalse(isValidConversationId(""))
        assertFalse(isValidConversationId("a".repeat(129)))
        assertFalse(isValidConversationId("../other"))
        assertFalse(isValidConversationId("id?token=secret"))
        assertFalse(isValidConversationId("id with spaces"))
    }
}
