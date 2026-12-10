package dev.rollink.curhato.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SessionSocketIntegrationTest {
    private val server = MockWebServer()
    private val client = OkHttpClient()

    @Before
    fun startServer() {
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    @Test
    fun sendsSessionKeyInFirstAuthFrameAndReceivesValidFramesOnly() = runBlocking {
        val authFrame = CompletableDeferred<String>()
        val receivedFrame = CompletableDeferred<String>()
        server.enqueue(
            MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (authFrame.complete(text)) {
                        webSocket.send("not-json")
                        webSocket.send("""{"type":"delta","kind":"text","content":"answer"}""")
                        webSocket.close(1000, "complete")
                    }
                }
            }),
        )

        val socket = SessionSocket(client, Json)
        var connected = false
        val closeCode = withTimeout(5_000) {
            socket.run(
                url = server.url("/sockets/session/c1").toString(),
                sessionKey = "private-session-secret",
                onConnected = { connected = true },
            ) { frame ->
                receivedFrame.complete(frame.toString())
            }
        }

        assertTrue(connected)
        assertEquals(1000, closeCode)
        val request = server.takeRequest()
        assertEquals("/sockets/session/c1", request.path)
        assertFalse(request.path.orEmpty().contains("private-session-secret"))

        val auth = Json.parseToJsonElement(authFrame.await()).jsonObject
        assertEquals("auth", auth["type"]?.jsonPrimitive?.content)
        assertEquals("private-session-secret", auth["session_api_key"]?.jsonPrimitive?.content)

        val frame = Json.parseToJsonElement(receivedFrame.await()).jsonObject
        assertEquals("delta", frame["type"]?.jsonPrimitive?.content)
        assertEquals("answer", frame["content"]?.jsonPrimitive?.content)
    }

    @Test
    fun cancellingSessionClosesTheWebSocketInsteadOfLeavingItRunning() = runBlocking {
        val connected = CompletableDeferred<Unit>()
        val serverClosed = CompletableDeferred<Unit>()
        server.enqueue(
            MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    connected.complete(Unit)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, "acknowledged")
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    serverClosed.complete(Unit)
                }
            }),
        )

        val job = launch {
            SessionSocket(client, Json).run(
                url = server.url("/sockets/session/cancel").toString(),
                sessionKey = "session",
                onConnected = { connected.complete(Unit) },
            ) { }
        }

        withTimeout(5_000) { connected.await() }
        job.cancelAndJoin()
        withTimeout(5_000) { serverClosed.await() }
        assertTrue(job.isCancelled)
        assertEquals(1, server.requestCount)
        assertFalse(job.isActive)
    }
}
