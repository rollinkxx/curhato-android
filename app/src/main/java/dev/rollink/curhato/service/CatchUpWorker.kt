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
            decideNotification(fresh)?.let { decision ->
                Notifications.notifyEvent(applicationContext, id, title, decision.text, done = decision.done)
            }
        }
        return Result.success()
    }
}
