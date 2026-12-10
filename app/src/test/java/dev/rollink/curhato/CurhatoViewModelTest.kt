package dev.rollink.curhato

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.SecretBox
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.SessionSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.atomic.AtomicReference
import dev.rollink.curhato.data.Conversation
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CurhatoViewModelTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val heldCertificate = HeldCertificate.Builder()
        .commonName("localhost")
        .addSubjectAlternativeName("localhost")
        .build()
    private val serverCertificates = HandshakeCertificates.Builder()
        .heldCertificate(heldCertificate)
        .build()
    private val clientCertificates = HandshakeCertificates.Builder()
        .addTrustedCertificate(heldCertificate.certificate)
        .build()
    private val secretBox = TestSecretBox()
    private val clients = mutableListOf<OkHttpClient>()
    private var activeViewModel: CurhatoViewModel? = null

    private fun newClient(): OkHttpClient = OkHttpClient.Builder()
        .sslSocketFactory(clientCertificates.sslSocketFactory(), clientCertificates.trustManager)
        .build()
        .also(clients::add)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        app.getSharedPreferences("curhato.profile", 0).edit().clear().commit()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start()
    }

    @After
    fun tearDown() {
        runCatching { activeViewModel?.logout() }
        server.shutdown()
        clients.forEach {
            it.dispatcher.executorService.shutdown()
            it.connectionPool.evictAll()
        }
        Dispatchers.resetMain()
    }

    @Test
    fun loginLoadsIdentityAndConversationsThenLogoutClearsSession() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"id":"user-1","email":"qa@example.test"}"""))
        server.enqueue(MockResponse().setBody("""{"items":[]}"""))

        val prefs = SecurePrefs(app, secretBox).apply { baseUrl = server.url("/").toString() }
        val api = OpenHandsApi(server.url("/").toString(), newClient())
        val viewModel = CurhatoViewModel(
            app,
            prefs,
            api,
            SessionSocket(newClient(), OpenHandsApi.defaultJson()),
        )
        activeViewModel = viewModel

        viewModel.login("Bearer test-token-123456")

        val signedIn = withTimeout(10_000) {
            viewModel.state.first {
                it.screen == Screen.HOME && it.busy == null && !it.conversationsLoading
            }
        }
        assertEquals("qa@example.test", signedIn.email)
        assertEquals("test-token-123456", signedIn.token)
        assertEquals("test-token-123456", prefs.token)

        val identityRequest = server.takeRequest()
        assertEquals("/api/v1/users/me", identityRequest.path)
        assertEquals("Bearer test-token-123456", identityRequest.getHeader("Authorization"))
        val listRequest = server.takeRequest()
        assertEquals("/api/v1/app-conversations/search", listRequest.requestUrl?.encodedPath)

        viewModel.logout()

        assertEquals(Screen.AUTH, viewModel.state.value.screen)
        assertNull(prefs.token)
        assertNull(prefs.email)
    }

    @Test
    fun conversationStreamsDurableAgentEventsAndSendsUserMessage() = runBlocking {
        val authFrame = AtomicReference<String?>()
        val sendRecord = AtomicReference<RecordedRequest?>()
        val socketClient = newClient()
        val httpClient = newClient()
        val api = OpenHandsApi(server.url("/").toString(), httpClient)
        val prefs = SecurePrefs(app, secretBox).apply {
            baseUrl = server.url("/").toString()
            backgroundEnabled = false
        }

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.requestUrl?.encodedPath) {
                    "/api/v1/users/me" ->
                        MockResponse().setBody("""{"id":"user-1","email":"qa@example.test"}""")

                    "/api/v1/app-conversations/search" ->
                        MockResponse().setBody("""{"items":[]}""")

                    "/api/v1/conversation/conversation-1/events/search" ->
                        MockResponse().setBody("""{"items":[]}""")

                    "/api/v1/app-conversations/conversation-1/send-message" -> {
                        sendRecord.set(request)
                        MockResponse().setBody("""{"success":true,"sandbox_status":"RUNNING"}""")
                    }

                    "/sockets/session/conversation-1" ->
                        MockResponse().withWebSocketUpgrade(
                            object : WebSocketListener() {
                                override fun onMessage(webSocket: WebSocket, text: String) {
                                    val frame = runCatching {
                                        Json.parseToJsonElement(text).jsonObject
                                    }.getOrNull() ?: return
                                    if (frame["type"]?.jsonPrimitive?.content != "auth") return
                                    authFrame.set(text)
                                    webSocket.send(
                                        """{"type":"delta","kind":"text","content":"partial agent response"}""",
                                    )
                                    Thread {
                                        Thread.sleep(250)
                                        webSocket.send(
                                            """{"type":"durable","seq":1,"event":{"id":"agent-message-1","timestamp":"2026-12-10T04:00:00Z","kind":"MessageEvent","llm_message":{"role":"assistant","content":[{"type":"text","text":"complete agent response"}]}}}""",
                                        )
                                    }.start()
                                }

                                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                                    webSocket.close(1000, "test cleanup")
                                }
                            },
                        )

                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val viewModel = CurhatoViewModel(
            app,
            prefs,
            api,
            SessionSocket(socketClient, OpenHandsApi.defaultJson()),
        )
        activeViewModel = viewModel

        viewModel.login("Bearer test-token-123456")
        withTimeout(10_000) {
            viewModel.state.first { it.screen == Screen.HOME && it.busy == null && !it.conversationsLoading }
        }

        val partialResponse = async {
            withTimeout(10_000) {
                viewModel.state.first { it.streamingText == "partial agent response" }
            }
        }
        viewModel.openConversation(
            Conversation(
                id = "conversation-1",
                sandboxId = "sandbox-1",
                sandboxStatus = "RUNNING",
                conversationUrl = server.url("/api/conversations/conversation-1").toString(),
                sessionApiKey = "private-runtime-key",
                title = "CI diagnosis",
            ),
        )

        partialResponse.await()
        val durableState = withTimeout(10_000) {
            viewModel.state.first { state ->
                state.timeline.filterIsInstance<MessageItem>().any {
                    it.role == Role.AGENT && it.text == "complete agent response"
                }
            }
        }
        assertEquals("LIVE", durableState.connection.name)
        assertEquals(
            "auth",
            Json.parseToJsonElement(authFrame.get() ?: error("WebSocket auth frame missing"))
                .jsonObject["type"]?.jsonPrimitive?.content,
        )

        viewModel.send("  Please inspect the failing test  ")
        val sentState = withTimeout(10_000) {
            viewModel.state.first { state ->
                state.busy == null && state.timeline.filterIsInstance<MessageItem>().any {
                    it.role == Role.USER && it.text == "Please inspect the failing test"
                }
            }
        }
        assertEquals("conversation-1", sentState.active?.id)

        val sentRequest = sendRecord.get() ?: error("send-message request was not received")
        assertEquals("POST", sentRequest.method)
        assertEquals(
            "/api/v1/app-conversations/conversation-1/send-message",
            sentRequest.path,
        )
        assertEquals("Bearer test-token-123456", sentRequest.getHeader("Authorization"))
        assertTrue(sentRequest.getHeader("Idempotency-Key")?.startsWith("curhato-") == true)
        assertEquals("user", Json.parseToJsonElement(sentRequest.body.clone().readUtf8())
            .jsonObject["role"]?.jsonPrimitive?.content)

        viewModel.logout()
        assertEquals(Screen.AUTH, viewModel.state.value.screen)
    }

}

private class TestSecretBox : SecretBox {
    override fun seal(plain: String): String = "test-sealed:" + plain
    override fun open(sealed: String): String? =
        sealed.takeIf { it.startsWith("test-sealed:") }?.removePrefix("test-sealed:")
}
