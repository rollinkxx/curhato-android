package dev.rollink.curhato

import dev.rollink.curhato.data.ErrorItem
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.service.decideNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeciderTest {
    @Test
    fun `error wins over agent text`() {
        val decision = decideNotification(
            listOf(
                MessageItem("m", "1", Role.AGENT, "hello"),
                ErrorItem("e", "2", "Error", "boom"),
            ),
        )
        assertEquals("boom", decision?.text)
        assertTrue(decision?.done == true)
    }

    @Test
    fun `agent text notifies without done`() {
        val decision = decideNotification(listOf(MessageItem("m", "1", Role.AGENT, "hello")))
        assertEquals("hello", decision?.text)
        assertEquals(false, decision?.done)
    }

    @Test
    fun `finished status notifies done`() {
        val decision = decideNotification(listOf(StatusItem("s", "1", "finished")))
        assertEquals("Agent selesai.", decision?.text)
        assertTrue(decision?.done == true)
    }

    @Test
    fun `user-only events do not notify`() {
        assertNull(decideNotification(listOf(MessageItem("m", "1", Role.USER, "hi"))))
    }
}
