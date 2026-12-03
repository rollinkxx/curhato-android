package dev.rollink.curhato

import dev.rollink.curhato.data.ErrorItem
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.service.decideNotification
import dev.rollink.curhato.service.Notifications
import dev.rollink.curhato.service.hasTerminalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeciderTest {
    @Test
    fun `notification tags preserve distinct conversation ids with colliding hash codes`() {
        val first = "Aa"
        val second = "BB"
        assertEquals(first.hashCode(), second.hashCode())
        assertEquals(first, Notifications.eventNotificationTag(first))
        assertEquals(second, Notifications.eventNotificationTag(second))
        org.junit.Assert.assertNotEquals(
            Notifications.eventNotificationTag(first),
            Notifications.eventNotificationTag(second),
        )
    }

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
    fun `finished status takes precedence over agent message in the same batch`() {
        val decision = decideNotification(
            listOf(
                MessageItem("m", "1", Role.AGENT, "jawaban final"),
                StatusItem("s", "1", "finished"),
            ),
        )

        assertEquals("Agent selesai.", decision?.text)
        assertTrue(decision?.done == true)
    }

    @Test
    fun `only the latest execution status decides whether service can stop`() {
        assertTrue(hasTerminalStatus(listOf(StatusItem("a", "1", "running"), StatusItem("b", "2", "finished"))))
        assertTrue(!hasTerminalStatus(listOf(StatusItem("a", "1", "finished"), StatusItem("b", "2", "running"))))
        assertTrue(hasTerminalStatus(listOf(StatusItem("a", "1", "ERROR"))))
    }

    @Test
    fun `user-only events do not notify`() {
        assertNull(decideNotification(listOf(MessageItem("m", "1", Role.USER, "hi"))))
    }
}
