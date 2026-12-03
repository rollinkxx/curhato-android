package dev.rollink.curhato.data

import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ApiBoundedBodyTest {
    @Test
    fun `accepts body exactly at configured limit`() {
        val body = byteArrayOf(1, 2, 3).toResponseBody()

        assertArrayEquals(byteArrayOf(1, 2, 3), readBoundedBody(body, 3, 200))
    }

    @Test
    fun `rejects body larger than limit with supplied HTTP status`() {
        val body = byteArrayOf(1, 2, 3, 4).toResponseBody()

        val error = assertThrows(ApiException::class.java) {
            readBoundedBody(body, 3, 401)
        }

        assertEquals(401, error.status)
        assertEquals("Respons server melebihi batas ukuran yang diizinkan.", error.detail)
    }

    @Test
    fun `missing body is treated as empty`() {
        assertArrayEquals(ByteArray(0), readBoundedBody(null, 0, 200))
    }

    @Test
    fun `runtime headers omit bearer token but keep session key`() {
        val headers = apiRequestHeaders(
            token = "user-secret",
            extraHeaders = mapOf(
                "Authorization" to "Bearer injected-secret",
                "X-Session-API-Key" to "session-secret",
            ),
            includeBearer = false,
        )

        assertFalse(headers.containsKey("Authorization"))
        assertEquals("session-secret", headers["X-Session-API-Key"])
    }

    @Test
    fun `regular API headers retain bearer token`() {
        val headers = apiRequestHeaders("user-secret", emptyMap(), includeBearer = true)

        assertTrue(headers.containsKey("Authorization"))
        assertEquals("Bearer user-secret", headers["Authorization"])
    }
}
