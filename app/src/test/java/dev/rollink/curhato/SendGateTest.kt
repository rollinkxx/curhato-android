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
        assertFalse(isSandboxInactiveError("rate limit"))
    }
}
