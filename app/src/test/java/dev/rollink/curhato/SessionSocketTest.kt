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
            SessionSocket.socketUrl("https://host/api/conversations/abc", "abc", 7, "https://host"),
        )
        assertEquals(
            "https://host/prefix/sockets/session/abc",
            SessionSocket.socketUrl("https://host/prefix/api/conversations/abc", "abc", null, "https://host"),
        )
    }

    @Test
    fun `runtime url on another host is rejected`() {
        assertNull(
            SessionSocket.socketUrl("https://evil.example/api/conversations/abc", "abc", null, "https://host"),
        )
        assertNull(SessionSocket.socketUrl("http://host/api/conversations/abc", "abc", null, "https://host"))
    }

    @Test
    fun `malformed conversation url is rejected`() {
        assertNull(SessionSocket.socketUrl("not a url", "abc", null, "https://host"))
        assertNull(SessionSocket.socketUrl("https://host/no-marker", "abc", null, "https://host"))
    }
}
