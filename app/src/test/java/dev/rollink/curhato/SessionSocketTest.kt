package dev.rollink.curhato

import dev.rollink.curhato.data.SessionSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionSocketTest {
    @Test
    fun `socket path keeps the runtime prefix and cursor`() {
        assertEquals(
            "https://host/sockets/session/abc?after_seq=7",
            SessionSocket.socketUrl("https://host/api/conversations/abc", "abc", 7),
        )
        assertEquals(
            "https://host/prefix/sockets/session/abc",
            SessionSocket.socketUrl("https://host/prefix/api/conversations/abc", "abc", null),
        )
    }

    @Test
    fun `malformed conversation url is rejected`() {
        assertNull(SessionSocket.socketUrl("not a url", "abc", null))
        assertNull(SessionSocket.socketUrl("https://host/no-marker", "abc", null))
    }
}
