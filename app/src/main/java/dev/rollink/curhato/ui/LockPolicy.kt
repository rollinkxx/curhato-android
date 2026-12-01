package dev.rollink.curhato.ui

/**
 * Decides when the app must re-authenticate. A fresh process always starts locked, and a
 * background stay longer than [relockAfterMs] locks again; short trips (rotation, chooser)
 * do not.
 */
class LockPolicy(private val relockAfterMs: Long = DEFAULT_RELOCK_MS) {
    private var lockedForProcess = true
    private var backgroundedAtMillis: Long? = null

    fun requiresAuth(nowMillis: Long, enabled: Boolean, hasSession: Boolean): Boolean {
        if (!enabled || !hasSession) return false
        val since = backgroundedAtMillis
        if (!lockedForProcess && since != null && nowMillis - since >= relockAfterMs) {
            lockedForProcess = true
        }
        return lockedForProcess
    }

    fun onBackground(nowMillis: Long) {
        backgroundedAtMillis = nowMillis
    }

    fun onForeground() {
        backgroundedAtMillis = null
    }

    fun onAuthenticated() {
        lockedForProcess = false
        backgroundedAtMillis = null
    }

    fun onSessionEnded() {
        lockedForProcess = true
        backgroundedAtMillis = null
    }

    companion object {
        const val DEFAULT_RELOCK_MS = 30_000L
    }
}
