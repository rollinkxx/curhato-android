package dev.rollink.curhato

import dev.rollink.curhato.ui.homeConnectionLabel
import dev.rollink.curhato.ui.isActiveConversationStatus
import dev.rollink.curhato.ui.shouldShowRiskPill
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
    fun `active conversation states include queued paused and setup states consistently`() {
        listOf("running", "STARTING", "PAUSED", "WORKING", "WAITING_FOR_SANDBOX", "PREPARING_REPOSITORY").forEach {
            assertTrue("$it should be shown as active", isActiveConversationStatus(it))
        }
        listOf(null, "", "FINISHED", "ERROR", "MISSING").forEach {
            assertFalse("$it should not be shown as active", isActiveConversationStatus(it))
        }
    }

    @Test
    fun `home connection label follows offline state`() {
        assertEquals("offline", homeConnectionLabel(true))
        assertEquals("online", homeConnectionLabel(false))
    }

    @Test
    fun `only elevated risk earns a pill`() {
        assertTrue(shouldShowRiskPill("HIGH"))
        assertTrue(shouldShowRiskPill("medium"))
        assertTrue(shouldShowRiskPill(" MEDIUM "))
        assertFalse(shouldShowRiskPill("LOW"))
        assertFalse(shouldShowRiskPill(null))
        assertFalse(shouldShowRiskPill(""))
    }
}
