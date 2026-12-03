package dev.rollink.curhato

import dev.rollink.curhato.data.isSandboxInactiveError
import dev.rollink.curhato.data.needsSandboxWake
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SendGateTest {
    @Test
    fun `paused and starting sandboxes need a wake`() {
        assertTrue(needsSandboxWake("PAUSED"))
        assertTrue(needsSandboxWake("starting"))
        assertTrue(needsSandboxWake("MISSING"))
        assertTrue(needsSandboxWake("ERROR"))
        assertFalse(needsSandboxWake("RUNNING"))
        assertFalse(needsSandboxWake(null))
    }

    @Test
    fun `sandbox inactive errors are recognized`() {
        assertTrue(isSandboxInactiveError("Sandbox is not running"))
        assertTrue(isSandboxInactiveError("conversation paused"))
        assertTrue(isSandboxInactiveError("sandbox inactive"))
        assertTrue(isSandboxInactiveError("Runtime is not running"))
        assertFalse(isSandboxInactiveError("rate limit"))
        assertFalse(isSandboxInactiveError("sandbox request timed out"))
        assertFalse(isSandboxInactiveError("error while creating sandbox"))
        assertFalse(isSandboxInactiveError("message contains the word paused but no runtime state"))
    }
}
