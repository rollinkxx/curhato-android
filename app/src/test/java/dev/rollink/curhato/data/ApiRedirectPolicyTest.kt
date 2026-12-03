package dev.rollink.curhato.data

import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiRedirectPolicyTest {
    @Test
    fun `runtime client disables redirects without changing the regular API client`() {
        val regularClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val api = OpenHandsApi(baseUrl = "https://trusted.example", client = regularClient)

        assertFalse(api.runtimeClient.followRedirects)
        assertFalse(api.runtimeClient.followSslRedirects)
        assertTrue(regularClient.followRedirects)
        assertTrue(regularClient.followSslRedirects)
    }
}
