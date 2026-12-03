package dev.rollink.curhato.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import androidx.core.app.NotificationCompat
import dev.rollink.curhato.MainActivity
import dev.rollink.curhato.R

object Notifications {
    const val CHANNEL_SERVICE = "agent_service"
    const val CHANNEL_EVENTS = "agent_events"
    const val SERVICE_ID = 3101
    const val EXTRA_CONVERSATION_ID = "dev.rollink.curhato.CONVERSATION_ID"
    const val ACTION_STOP = "dev.rollink.curhato.action.STOP"
    internal const val EVENT_ID = 4100
    private val posted = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    internal fun eventNotificationTag(conversationId: String): String = conversationId

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val service = NotificationChannel(
            CHANNEL_SERVICE,
            "Aktivitas agent",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Notifikasi senyap saat agent Curhato bekerja."
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        val events = NotificationChannel(
            CHANNEL_EVENTS,
            "Hasil agent",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Agent selesai, error, atau mengirim balasan saat aplikasi ditutup."
            enableVibration(true)
        }
        manager.createNotificationChannel(service)
        manager.createNotificationChannel(events)
    }

    fun serviceNotification(context: Context): Notification {
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_curhato)
            .setContentTitle("Curhato")
            .setContentText("Agent bekerja")
            .build()
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_curhato)
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setColor(0xFF5EEAD4.toInt())
            .setContentTitle("Curhato")
            .setContentText("Agent sedang bekerja")
            .setSubText("Ketuk untuk membuka cockpit")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context, null))
            .build()
    }

    fun notifyEvent(
        context: Context,
        conversationId: String,
        title: String?,
        text: String,
        done: Boolean = false,
    ) {
        if (!notificationsEnabled(context)) return
        ensureChannels(context)
        val safeTitle = title?.takeIf { it.isNotBlank() } ?: "Curhato"
        val preview = text.replace('\n', ' ').take(240).ifBlank { "Ada aktivitas baru dari agent." }
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_curhato)
            .setContentTitle("Curhato")
            .setContentText("Ada update dari agent")
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_curhato)
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setColor(0xFF5EEAD4.toInt())
            .setContentTitle(safeTitle)
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(openApp(context, conversationId))
            .addAction(0, "Stop", stopAction(context, conversationId))
            .apply { if (done) setSubText("Selesai") }
            .build()
        val tag = eventNotificationTag(conversationId)
        posted += tag
        context.getSystemService(NotificationManager::class.java)?.notify(tag, EVENT_ID, notification)
    }

    fun clearEvents(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        synchronized(posted) { posted.toList() }.forEach { tag -> manager.cancel(tag, EVENT_ID) }
        posted.clear()
    }

    fun openApp(context: Context, conversationId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (conversationId != null) {
            intent.setData(Uri.parse("curhato://conversation/${Uri.encode(conversationId)}"))
            intent.putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        return PendingIntent.getActivity(
            context,
            conversationId?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopAction(context: Context, conversationId: String): PendingIntent {
        val intent = Intent(context, AgentService::class.java)
            .setAction(ACTION_STOP)
            .setData(Uri.parse("curhato://conversation/${Uri.encode(conversationId)}/stop"))
            .putExtra(EXTRA_CONVERSATION_ID, conversationId)
        return PendingIntent.getService(
            context,
            conversationId.hashCode() + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationsEnabled(context: Context): Boolean =
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrDefault(false)
}
