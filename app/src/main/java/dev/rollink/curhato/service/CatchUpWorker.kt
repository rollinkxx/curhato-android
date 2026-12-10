package dev.rollink.curhato.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import dev.rollink.curhato.CurhatoApplication
import dev.rollink.curhato.data.ApiException
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.advanceEventCursor
import dev.rollink.curhato.data.eventsAfterCursor
import dev.rollink.curhato.data.normalizeEvents
import dev.rollink.curhato.data.rawEventId
import dev.rollink.curhato.widget.CurhatoWidgetProvider

/** Safety net when the foreground service was killed by the OEM. Runs every 15 minutes. */
class CatchUpWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): ListenableWorker.Result {
        val prefs = SecurePrefs(applicationContext)
        return performCatchUp(
            context = applicationContext,
            prefs = prefs,
            api = OpenHandsApi(prefs.baseUrl),
            foreground = CurhatoApplication.foreground,
            refreshWidget = { CurhatoWidgetProvider.refresh(applicationContext) },
            notify = { id, title, decision ->
                Notifications.notifyEvent(
                    applicationContext,
                    id,
                    title,
                    decision.text,
                    done = decision.done,
                )
            },
        )
    }
}

/**
 * One deterministic catch-up pass. Android side effects are injected so the same
 * cursor/filter/retry logic can be verified with a controlled HTTP response.
 */
internal suspend fun performCatchUp(
    context: Context,
    prefs: SecurePrefs,
    api: OpenHandsApi,
    foreground: Boolean,
    refreshWidget: () -> Unit = { CurhatoWidgetProvider.refresh(context) },
    notify: (conversationId: String, title: String?, decision: NotificationDecision) -> Unit =
        { id, title, decision ->
            Notifications.notifyEvent(context, id, title, decision.text, done = decision.done)
        },
): ListenableWorker.Result {
    if (!prefs.backgroundEnabled) return ListenableWorker.Result.success()
    val token = prefs.token ?: return ListenableWorker.Result.success()
    val id = prefs.activeConversationId ?: return ListenableWorker.Result.success()
    val page = try {
        api.events(token, id)
    } catch (e: Exception) {
        if (e is ApiException && e.isUnauthorized) return ListenableWorker.Result.success()
        return ListenableWorker.Result.retry()
    }
    val cursor = prefs.notificationCursor()
    val freshRaw = eventsAfterCursor(page.items, cursor)
    if (freshRaw.isEmpty()) return ListenableWorker.Result.success()
    val freshIds = freshRaw.mapNotNull(::rawEventId).toSet()
    val fresh = normalizeEvents(page.items.reversed()).filter { it.id in freshIds }
    prefs.storeNotificationCursor(advanceEventCursor(cursor, freshRaw))
    refreshWidget()
    if (!foreground) {
        decideNotification(fresh)?.let { decision -> notify(id, prefs.activeTitle, decision) }
    }
    return ListenableWorker.Result.success()
}
