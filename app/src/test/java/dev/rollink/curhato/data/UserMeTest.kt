package dev.rollink.curhato.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the login contract: the real /api/v1/users/me payload carries ~40 fields,
 * so the parser must ignore unknown keys instead of failing the sign-in.
 */
class UserMeTest {
    private fun fixture(): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("users-me.json")).bufferedReader().readText()

    @Test
    fun `real users-me payload decodes to id and email`() {
        val me = OpenHandsApi.defaultJson().decodeFromString(UserMe.serializer(), fixture())
        assertEquals("user-1234", me.id)
        assertEquals("user@example.com", me.email)
    }

    @Test
    fun `payload without optional fields still decodes`() {
        val me = OpenHandsApi.defaultJson().decodeFromString(UserMe.serializer(), """{"id":"x"}""")
        assertEquals("x", me.id)
        assertEquals(null, me.email)
    }
}
