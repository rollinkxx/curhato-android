package dev.rollink.curhato.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenHandsApiContractTest {
    private val server = MockWebServer()
    private val api by lazy {
        OpenHandsApi(
            baseUrl = server.url("/").toString(),
            client = OkHttpClient.Builder().followRedirects(true).followSslRedirects(true).build(),
        )
    }

    @Before
    fun startServer() {
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    @Test
    fun meUsesBearerAuthenticationAndParsesIdentity() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"id":"user-1","email":"qa@example.test"}"""))

        val me = api.me("user-token")

        assertEquals("user-1", me.id)
        assertEquals("qa@example.test", me.email)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/users/me", request.path)
        assertEquals("Bearer user-token", request.getHeader("Authorization"))
        assertEquals("application/json", request.getHeader("Accept"))
    }

    @Test
    fun sendMessageCarriesIdempotencyKeyAndBothTextAndImageParts() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"success":true,"sandbox_status":"RUNNING"}"""))

        val result = api.sendMessage(
            token = "user-token",
            id = "conversation-1",
            text = "Please inspect this image",
            idempotencyKey = "request-unique-1",
            images = listOf("data:image/jpeg;base64,ZmFrZQ=="),
        )

        assertTrue(result.success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/app-conversations/conversation-1/send-message", request.path)
        assertEquals("Bearer user-token", request.getHeader("Authorization"))
        assertEquals("request-unique-1", request.getHeader("Idempotency-Key"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("user", body["role"]?.jsonPrimitive?.content)
        val parts = body["content"]!!.jsonArray
        assertEquals("text", parts[0].jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("Please inspect this image", parts[0].jsonObject["text"]?.jsonPrimitive?.content)
        assertEquals("image", parts[1].jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("data:image/jpeg;base64,ZmFrZQ==", parts[1].jsonObject["image_urls"]!!.jsonArray[0].jsonPrimitive.content)
    }

    @Test
    fun runtimeActionUsesSessionKeyAndDoesNotFollowRedirects() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "/capture-redirect"),
        )
        val conversation = Conversation(
            id = "conversation-1",
            conversationUrl = server.url("/api/conversations/conversation-1").toString(),
            sessionApiKey = "private-session-key",
        )

        var status: Int? = null
        try {
            api.runtimeAction("user-token", conversation, "interrupt")
        } catch (error: ApiException) {
            status = error.status
        }

        assertEquals(302, status)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/conversations/conversation-1/interrupt", request.path)
        assertEquals("Bearer user-token", request.getHeader("Authorization"))
        assertEquals("private-session-key", request.getHeader("X-Session-API-Key"))
        assertEquals(1, server.requestCount)
        assertFalse(request.requestUrl.toString().contains("private-session-key"))
    }
}
