package dev.rollink.curhato.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.SecretBox
import dev.rollink.curhato.data.SecurePrefs
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CatchUpWorkerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val clients = mutableListOf<OkHttpClient>()
    private val box = CatchUpSecretBox()
    private lateinit var prefs: SecurePrefs
    private lateinit var api: OpenHandsApi

    @Before
    fun setUp() {
        context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE).edit().clear().commit()
        prefs = SecurePrefs(context, box)
        val client = OkHttpClient().also(clients::add)
        server.start()
        api = OpenHandsApi(server.url("/").toString(), client)
    }

    @After
    fun tearDown() {
        server.shutdown()
        clients.forEach {
            it.dispatcher.executorService.shutdown()
            it.connectionPool.evictAll()
        }
    }

    @Test
    fun backgroundDisabledReturnsWithoutNetworkOrCredentialAccess() = runBlocking {
        prefs.backgroundEnabled = false
        prefs.token = null

        val result = performCatchUp(context, prefs, api, foreground = false)

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun missingTokenOrConversationReturnsWithoutNetwork() = runBlocking {
        prefs.backgroundEnabled = true
        prefs.token = "valid-token-for-test"
        prefs.activeConversationId = null

        val noConversation = performCatchUp(context, prefs, api, foreground = false)
        prefs.token = null
        prefs.activeConversationId = "conversation-1"
        val noToken = performCatchUp(context, prefs, api, foreground = false)

        assertTrue(noConversation is ListenableWorker.Result.Success)
        assertTrue(noToken is ListenableWorker.Result.Success)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun newAgentEventAdvancesCursorRefreshesWidgetAndNotifiesOnlyOnce() = runBlocking {
        prefs.backgroundEnabled = true
        prefs.token = "valid-token-for-test"
        prefs.activeConversationId = "conversation-1"
        prefs.activeTitle = "Review"
        val event = """{"id":"evt-1","timestamp":"2026-12-10T04:00:00Z","kind":"MessageEvent","llm_message":{"role":"assistant","content":[{"type":"text","text":"The build is fixed."}]}}"""
        server.enqueue(MockResponse().setBody("""{"items":[$event]}"""))
        server.enqueue(MockResponse().setBody("""{"items":[$event]}"""))
        var refreshes = 0
        val notifications = mutableListOf<NotificationDecision>()
        val refresh: () -> Unit = { refreshes++; Unit }
        val notify: (String, String?, NotificationDecision) -> Unit = { id, title, decision ->
            assertEquals("conversation-1", id)
            assertEquals("Review", title)
            notifications += decision
        }

        val first = performCatchUp(context, prefs, api, foreground = false, refreshWidget = refresh, notify = notify)
        val second = performCatchUp(context, prefs, api, foreground = false, refreshWidget = refresh, notify = notify)

        assertTrue(first is ListenableWorker.Result.Success)
        assertTrue(second is ListenableWorker.Result.Success)
        assertEquals(1, notifications.size)
        assertEquals("The build is fixed.", notifications.single().text)
        assertEquals(false, notifications.single().done)
        assertEquals(1, refreshes)
        assertTrue(prefs.notificationCursor().timestampMillis > 0L)
        assertEquals(setOf("evt-1"), prefs.notificationCursor().eventIdsAtTimestamp)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun foregroundModeAdvancesCursorWithoutPostingNotification() = runBlocking {
        prefs.backgroundEnabled = true
        prefs.token = "valid-token-for-test"
        prefs.activeConversationId = "conversation-1"
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"id":"evt-2","timestamp":"2026-12-10T04:01:00Z","kind":"MessageEvent","llm_message":{"role":"assistant","content":[{"type":"text","text":"Done."}]}}]}""",
            ),
        )
        var notifications = 0

        val result = performCatchUp(
            context, prefs, api, foreground = true,
            notify = { _, _, _ -> notifications++ },
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, notifications)
        assertTrue(prefs.notificationCursor().timestampMillis > 0L)
    }

    @Test
    fun unauthorizedResponseDoesNotRetryAndNetworkFailureRetries() = runBlocking {
        prefs.backgroundEnabled = true
        prefs.token = "valid-token-for-test"
        prefs.activeConversationId = "conversation-1"
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"detail":"expired"}"""))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val unauthorized = performCatchUp(context, prefs, api, foreground = false)
        val networkFailure = performCatchUp(context, prefs, api, foreground = false)

        assertTrue(unauthorized is ListenableWorker.Result.Success)
        assertTrue(networkFailure is ListenableWorker.Result.Retry)
        assertEquals(2, server.requestCount)
    }
}

private class CatchUpSecretBox : SecretBox {
    override fun seal(plain: String): String = "test-sealed:" + plain
    override fun open(sealed: String): String? =
        sealed.takeIf { it.startsWith("test-sealed:") }?.removePrefix("test-sealed:")
}
