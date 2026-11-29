package dev.rollink.curhato

import dev.rollink.curhato.data.runtimeActionUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class RuntimeActionUrlTest {
    @Test
    fun `builds a single conversation path`() {
        assertEquals(
            "https://host/api/conversations/abc/pause",
            runtimeActionUrl("https://host/api/conversations/abc", "abc", "pause"),
        )
    }

    @Test
    fun `keeps the runtime prefix`() {
        assertEquals(
            "https://host/prefix/api/conversations/abc/interrupt",
            runtimeActionUrl("https://host/prefix/api/conversations/abc/", "abc", "interrupt"),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a mismatched conversation url`() {
        runtimeActionUrl("https://host/api/conversations/other", "abc", "pause")
    }
}
