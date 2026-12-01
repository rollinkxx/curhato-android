package dev.rollink.curhato

import dev.rollink.curhato.data.ApiException
import dev.rollink.curhato.data.AppError
import dev.rollink.curhato.data.marksOffline
import dev.rollink.curhato.data.toAppError
import dev.rollink.curhato.data.userMessage
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorTest {
    @Test
    fun `unauthorized maps to auth`() {
        assertTrue(ApiException(401, "nope").toAppError() is AppError.Auth)
        assertTrue(ApiException(403, "nope").toAppError() is AppError.Auth)
    }

    @Test
    fun `rate limit maps to rate limit`() {
        assertTrue(ApiException(429, "slow down").toAppError() is AppError.RateLimit)
    }

    @Test
    fun `io failure maps to network`() {
        assertTrue(IOException("offline").toAppError() is AppError.Network)
    }

    @Test
    fun `server failure keeps status`() {
        val error = ApiException(500, "boom").toAppError()
        assertTrue(error is AppError.Server)
        assertEquals(500, (error as AppError.Server).status)
    }

    @Test
    fun `validation and unknown have human messages`() {
        assertTrue(IllegalArgumentException("bad").toAppError() is AppError.Validation)
        assertTrue(ApiException(400, "").toAppError() is AppError.Validation)
        assertTrue(RuntimeException("oops").toAppError() is AppError.Unknown)
        assertTrue(AppError.Auth().userMessage().contains("Masuk ulang"))
        assertTrue(AppError.Network().userMessage().contains("koneksi"))
    }

    @Test
    fun `only connectivity failures mark the app offline`() {
        assertTrue(IOException("timeout").marksOffline())
        assertTrue(java.net.SocketTimeoutException("timeout").marksOffline())
        assertTrue(!ApiException(500, "boom").marksOffline())
        assertTrue(!ApiException(404, "gone").marksOffline())
        assertTrue(!IllegalStateException("state").marksOffline())
        assertTrue(!RuntimeException("oops").marksOffline())
    }
}
