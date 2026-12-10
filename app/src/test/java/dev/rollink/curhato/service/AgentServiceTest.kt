package dev.rollink.curhato.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import dev.rollink.curhato.data.EventCursor
import dev.rollink.curhato.data.SecretBox
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.OpenHandsApi
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AgentServiceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private var controller: org.robolectric.android.controller.ServiceController<AgentService>? = null

    @Before
    fun clearState() {
        context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun destroyService() {
        controller?.let { runCatching { it.destroy() } }
        controller = null
    }

    @Test
    fun startsAsForegroundStickyServiceAndStopsWhenSessionTokenIsMissing() {
        val serviceController = Robolectric.buildService(
            AgentService::class.java,
            Intent(context, AgentService::class.java),
        ).create()
        controller = serviceController
        val service = serviceController.get()
        val started = service.onStartCommand(Intent(context, AgentService::class.java), 0, 1)

        assertEquals(Service.START_STICKY, started)
        assertNotNull(shadowOf(service).lastForegroundNotification)

        // The polling coroutine must close the service rather than keep an idle
        // foreground notification alive when there is no authenticated session.
        val deadline = System.currentTimeMillis() + 3_000L
        while (!shadowOf(controller!!.get()).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            Thread.sleep(25)
        }
        assertTrue("service should stop itself without a session token", shadowOf(controller!!.get()).isStoppedBySelf)
    }
    @Test
    fun pollsAuthenticatedConversationAndNotifiesOnTerminalEvent() {
        val server = MockWebServer()
        server.start()
        try {
            val prefs = SecurePrefs(context, AgentServiceTestSecretBox()).apply {
                token = "service-test-token"
                // SecurePrefs intentionally rejects cleartext HTTP; the injected API factory below
                // points the service at MockWebServer without weakening production URL policy.
                activeConversationId = "conversation-42"
                activeTitle = "Integration"
                resetNotificationCursor(System.currentTimeMillis() - 60_000L)
            }
            val timestamp = DateTimeFormatter.ISO_INSTANT.format(Instant.now().truncatedTo(ChronoUnit.MILLIS))
            val body = """{"items":[{"id":"terminal-1","timestamp":"$timestamp","kind":"ConversationStateUpdateEvent","key":"execution_status","value":"finished"}]}"""
            server.enqueue(MockResponse().setBody(body))

            val serviceController = Robolectric.buildService(AgentService::class.java, Intent(context, AgentService::class.java)).create()
            controller = serviceController
            val service = serviceController.get()
            val notifications = mutableListOf<NotificationDecision>()
            service.prefsFactory = { prefs }
            service.apiFactory = { OpenHandsApi(server.url("/").toString()) }
            service.foregroundState = { false }
            service.refreshWidget = {}
            service.notifyAgent = { _, id, title, decision ->
                assertEquals("conversation-42", id)
                assertEquals("Integration", title)
                notifications += decision
            }
            service.onStartCommand(Intent(context, AgentService::class.java), 0, 2)

            val deadline = System.currentTimeMillis() + 5_000L
            while (!shadowOf(service).isStoppedBySelf && System.currentTimeMillis() < deadline) Thread.sleep(25)

            assertTrue("service must stop after terminal event", shadowOf(service).isStoppedBySelf)
            assertEquals(1, server.requestCount)
            val request = server.takeRequest()
            assertEquals("GET", request.method)
            assertEquals("/api/v1/conversation/conversation-42/events/search", request.requestUrl?.encodedPath)
            assertEquals("Bearer service-test-token", request.getHeader("Authorization"))
            assertEquals(1, notifications.size)
            assertEquals("Agent selesai.", notifications.single().text)
            assertTrue(notifications.single().done)
            assertTrue(prefs.notificationCursor().timestampMillis > 0L)
            assertEquals(setOf("terminal-1"), prefs.notificationCursor().eventIdsAtTimestamp)
        } finally {
            server.shutdown()
        }
    }
}

private class AgentServiceTestSecretBox : SecretBox {
    override fun seal(plain: String): String = "test-sealed:" + plain
    override fun open(sealed: String): String? = sealed.takeIf { it.startsWith("test-sealed:") }?.removePrefix("test-sealed:")
}
