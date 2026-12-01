package dev.rollink.curhato

import dev.rollink.curhato.ui.LockPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPolicyTest {
    @Test
    fun `disabled lock and missing session never lock`() {
        val policy = LockPolicy()
        assertFalse(policy.requiresAuth(0, enabled = false, hasSession = true))
        assertFalse(policy.requiresAuth(0, enabled = true, hasSession = false))
    }

    @Test
    fun `a fresh process starts locked`() {
        assertTrue(LockPolicy().requiresAuth(0, enabled = true, hasSession = true))
    }

    @Test
    fun `authentication unlocks until the app lingers in the background`() {
        val policy = LockPolicy(relockAfterMs = 30_000)
        assertTrue(policy.requiresAuth(1_000, enabled = true, hasSession = true))

        policy.onAuthenticated()
        assertFalse(policy.requiresAuth(2_000, enabled = true, hasSession = true))

        policy.onBackground(5_000)
        assertFalse(policy.requiresAuth(20_000, enabled = true, hasSession = true))
        assertTrue(policy.requiresAuth(40_000, enabled = true, hasSession = true))
    }

    @Test
    fun `a quick trip through the background keeps the app unlocked`() {
        val policy = LockPolicy(relockAfterMs = 30_000)
        policy.onAuthenticated()
        policy.onBackground(10_000)

        assertFalse(policy.requiresAuth(10_500, enabled = true, hasSession = true))
        policy.onForeground()
        assertFalse(policy.requiresAuth(11_000, enabled = true, hasSession = true))
    }

    @Test
    fun `relock decision survives a later quick resume`() {
        val policy = LockPolicy(relockAfterMs = 30_000)
        policy.onAuthenticated()
        policy.onBackground(0)

        assertTrue(policy.requiresAuth(60_000, enabled = true, hasSession = true))
        policy.onForeground()
        assertTrue(policy.requiresAuth(60_100, enabled = true, hasSession = true))
    }

    @Test
    fun `ending the session resets back to locked`() {
        val policy = LockPolicy()
        policy.onAuthenticated()
        policy.onSessionEnded()
        assertTrue(policy.requiresAuth(0, enabled = true, hasSession = true))
    }
}
