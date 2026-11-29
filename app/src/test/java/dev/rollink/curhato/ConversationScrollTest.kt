package dev.rollink.curhato

import dev.rollink.curhato.ui.TimelineWindow
import dev.rollink.curhato.ui.isNearBottom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationScrollTest {
    @Test
    fun `last index accounts for older, streaming, and spacer`() {
        assertEquals(3, TimelineWindow(false, 3, false).lastItemIndex)
        assertEquals(4, TimelineWindow(true, 3, false).lastItemIndex)
        assertEquals(5, TimelineWindow(true, 3, true).lastItemIndex)
        assertEquals(0, TimelineWindow(false, 0, false).lastItemIndex)
    }

    @Test
    fun `near bottom uses a two item threshold`() {
        assertTrue(isNearBottom(8, 10))
        assertTrue(isNearBottom(7, 10))
        assertFalse(isNearBottom(5, 10))
    }
}
