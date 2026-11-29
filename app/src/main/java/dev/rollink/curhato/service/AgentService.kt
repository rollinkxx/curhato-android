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
import dev.rollink.curhato.data.ErrorItem
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.data.eventTime
import dev.rollink.curhato.data.normalizeEvents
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
        val prefs = SecurePrefs(this)
        val api = OpenHandsApi(prefs.baseUrl)
        val token = prefs.token ?: run { stopSelf(); return }
        var cursor = prefs.lastNotifiedAt
        if (cursor <= 0L) {
            cursor = System.currentTimeMillis()
            prefs.lastNotifiedAt = cursor
        }
        while (scope.isActive) {
            cursor = maxOf(cursor, prefs.lastNotifiedAt)
            val id = prefs.activeConversationId
            if (id.isNullOrBlank()) break
            val page = try {
                api.events(token, id)
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    stopSelf()
                    return
                }
                delay(5_000)
                continue
            }
            val fresh = normalizeEvents(page.items.reversed()).filter { eventTime(it.timestamp) > cursor }
            if (fresh.isNotEmpty()) {
                cursor = fresh.maxOf { eventTime(it.timestamp) }
                prefs.lastNotifiedAt = cursor
                CurhatoWidgetProvider.refresh(this)
                if (!CurhatoApplication.foreground) {
                    val title = prefs.activeTitle
                    val error = fresh.filterIsInstance<ErrorItem>().lastOrNull()
                    val agent = fresh.filterIsInstance<MessageItem>().lastOrNull { it.role == Role.AGENT }
                    val status = fresh.filterIsInstance<StatusItem>().lastOrNull()?.status
                    when {
                        error != null -> Notifications.notifyEvent(this, id, title, error.detail, done = true)
                        agent != null -> Notifications.notifyEvent(this, id, title, agent.text)
                        status == "finished" -> Notifications.notifyEvent(this, id, title, "Agent selesai.", done = true)
                        status == "error" -> Notifications.notifyEvent(this, id, title, "Agent mengalami error.", done = true)
                    }
                }
            }
            delay(5_000)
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
