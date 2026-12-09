package dev.rollink.curhato

import org.junit.Assert.fail
import org.junit.Test

// Temporary probe: proves the emulator step still captures logcat and screenshots
// when the instrumented suite fails. Deleted before the fix is merged.
class DeliberateFailureTest {
    @Test
    fun alwaysFails() {
        fail("deliberate failure to exercise the failure path")
    }
}
