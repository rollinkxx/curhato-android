package dev.rollink.curhato.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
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

/** Safety net when the foreground service was killed by the OEM. Runs every 15 minutes. */
class CatchUpWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = SecurePrefs(applicationContext)
        if (!prefs.backgroundEnabled) return Result.success()
        val token = prefs.token ?: return Result.success()
        val id = prefs.activeConversationId ?: return Result.success()
        val api = OpenHandsApi(prefs.baseUrl)
        val page = try {
            api.events(token, id)
        } catch (e: Exception) {
            if (e is ApiException && e.isUnauthorized) return Result.success()
            return Result.retry()
        }
        val fresh = normalizeEvents(page.items.reversed()).filter { eventTime(it.timestamp) > prefs.lastNotifiedAt }
        if (fresh.isEmpty()) return Result.success()
        prefs.lastNotifiedAt = fresh.maxOf { eventTime(it.timestamp) }
        CurhatoWidgetProvider.refresh(applicationContext)
        if (!CurhatoApplication.foreground) {
            val title = prefs.activeTitle
            val error = fresh.filterIsInstance<ErrorItem>().lastOrNull()
            val agent = fresh.filterIsInstance<MessageItem>().lastOrNull { it.role == Role.AGENT }
            val status = fresh.filterIsInstance<StatusItem>().lastOrNull()?.status
            when {
                error != null -> Notifications.notifyEvent(applicationContext, id, title, error.detail, done = true)
                agent != null -> Notifications.notifyEvent(applicationContext, id, title, agent.text)
                status == "finished" -> Notifications.notifyEvent(applicationContext, id, title, "Agent selesai.", done = true)
                status == "error" -> Notifications.notifyEvent(applicationContext, id, title, "Agent mengalami error.", done = true)
            }
        }
        return Result.success()
    }
}
