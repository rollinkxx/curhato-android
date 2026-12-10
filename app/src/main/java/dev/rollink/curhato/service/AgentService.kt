package dev.rollink.curhato.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.rollink.curhato.CurhatoApplication
import dev.rollink.curhato.data.ApiException
import dev.rollink.curhato.data.EventCursor
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.advanceEventCursor
import dev.rollink.curhato.data.eventsAfterCursor
import dev.rollink.curhato.data.mergeEventCursors
import dev.rollink.curhato.data.normalizeEvents
import dev.rollink.curhato.data.rawEventId
import dev.rollink.curhato.widget.CurhatoWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while the app is backgrounded and watches the active
 * conversation over the App API. It deliberately polls instead of holding a socket:
 * the UI owns the real-time socket, this service only needs to notice completion.
 */
class AgentService : Service() {
    // Narrow dependency seams let Robolectric exercise the real service loop against
    // MockWebServer without replacing the production coroutine/API behavior.
    internal var prefsFactory: (Context) -> SecurePrefs = { SecurePrefs(it) }
    internal var apiFactory: (String) -> OpenHandsApi = { OpenHandsApi(it) }
    internal var foregroundState: () -> Boolean = { CurhatoApplication.foreground }
    internal var refreshWidget: (Context) -> Unit = { CurhatoWidgetProvider.refresh(it) }
    internal var notifyAgent: (Context, String, String?, NotificationDecision) -> Unit =
        { ctx, id, title, decision ->
            Notifications.notifyEvent(ctx, id, title, decision.text, done = decision.done)
        }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notifications.ensureChannels(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, Notifications.SERVICE_ID, Notifications.serviceNotification(this), type)

        if (intent?.action == Notifications.ACTION_STOP) {
            scope.launch { stopConversation(intent.getStringExtra(Notifications.EXTRA_CONVERSATION_ID)) }
            return START_STICKY
        }
        if (loopJob == null) loopJob = scope.launch { loop() }
        return START_STICKY
    }

    private suspend fun loop() {
        val prefs = prefsFactory(this)
        val api = apiFactory(prefs.baseUrl)
        val token = prefs.token ?: run { stopSelf(); return }
        var cursor = prefs.notificationCursor()
        if (cursor.timestampMillis <= 0L) {
            cursor = EventCursor(System.currentTimeMillis())
            prefs.storeNotificationCursor(cursor)
        }
        var pollDelayMs = 5_000L
        while (scope.isActive) {
            cursor = mergeEventCursors(cursor, prefs.notificationCursor())
            val id = prefs.activeConversationId
            if (id.isNullOrBlank()) break
            val page = try {
                api.events(token, id)
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    stopSelf()
                    return
                }
                delay(pollDelayMs)
                pollDelayMs = (pollDelayMs * 2).coerceAtMost(60_000L)
                continue
            }
            val normalized = normalizeEvents(page.items.reversed())
            val freshRaw = eventsAfterCursor(page.items, cursor)
            val freshIds = freshRaw.mapNotNull(::rawEventId).toSet()
            val fresh = normalized.filter { it.id in freshIds }
            if (freshRaw.isNotEmpty()) {
                pollDelayMs = 5_000L
                cursor = advanceEventCursor(cursor, freshRaw)
                prefs.storeNotificationCursor(cursor)
                refreshWidget(this)
                if (!foregroundState()) {
                    val title = prefs.activeTitle
                    decideNotification(fresh)?.let { decision ->
                        notifyAgent(this, id, title, decision)
                    }
                }
            }
            if (hasTerminalStatus(normalized)) break
            delay(pollDelayMs)
            pollDelayMs = (pollDelayMs * 2).coerceAtMost(60_000L)
        }
        stopSelf()
    }

    private suspend fun stopConversation(conversationId: String?) {
        val prefs = SecurePrefs(this)
        val token = prefs.token ?: return
        val id = conversationId ?: prefs.activeConversationId ?: return
        val api = OpenHandsApi(prefs.baseUrl)
        val conversation = runCatching { api.conversation(token, id) }.getOrNull() ?: return
        runCatching { api.runtimeAction(token, conversation, "interrupt") }
        Notifications.notifyEvent(this, id, prefs.activeTitle, "Stop dikirim.", done = true)
    }

    override fun onDestroy() {
        loopJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, AgentService::class.java))
            true
        }.getOrDefault(false)

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, AgentService::class.java)) }
        }
    }
}
