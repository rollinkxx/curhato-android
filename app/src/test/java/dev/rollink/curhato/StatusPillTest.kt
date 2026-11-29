package dev.rollink.curhato

import dev.rollink.curhato.ui.homeConnectionLabel
import dev.rollink.curhato.ui.shouldShowSandboxPill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusPillTest {
    @Test
    fun `duplicate sandbox and execution labels are hidden`() {
        assertFalse(shouldShowSandboxPill("RUNNING", "RUNNING"))
        assertFalse(shouldShowSandboxPill(null, "RUNNING"))
    }

    @Test
    fun `different states show both pills`() {
        assertTrue(shouldShowSandboxPill("PAUSED", "RUNNING"))
        assertTrue(shouldShowSandboxPill("RUNNING", "FINISHED"))
    }

    @Test
    fun `home connection label follows offline state`() {
        assertEquals("offline", homeConnectionLabel(true))
        assertEquals("online", homeConnectionLabel(false))
    }
}
