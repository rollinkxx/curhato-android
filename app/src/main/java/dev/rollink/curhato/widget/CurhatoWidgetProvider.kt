package dev.rollink.curhato.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.rollink.curhato.MainActivity
import dev.rollink.curhato.R
import dev.rollink.curhato.data.SecurePrefs

class CurhatoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views(context)) }
    }

    private fun views(context: Context): RemoteViews {
        val prefs = SecurePrefs(context)
        val activeId = prefs.activeConversationId
        val title = prefs.activeTitle?.takeIf { it.isNotBlank() } ?: "Curhato"
        val status = if (activeId == null) {
            "Belum ada percakapan aktif. Ketuk untuk mulai."
        } else {
            "Percakapan aktif · ketuk untuk membuka cockpit"
        }
        val mode = activeId?.let { prefs.modeFor(it) }
        val meta = when (mode) {
            "plan" -> "PLAN · read-only"
            "default" -> "CODE · eksekusi"
            else -> "Plan · Code · OpenHands"
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (activeId != null) putExtra("dev.rollink.curhato.CONVERSATION_ID", activeId)
        }
        val pending = PendingIntent.getActivity(
            context,
            activeId?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteViews(context.packageName, R.layout.widget_curhato).apply {
            setTextViewText(R.id.widget_title, title)
            setTextViewText(R.id.widget_status, status)
            setTextViewText(R.id.widget_meta, meta)
            setOnClickPendingIntent(R.id.widget_root, pending)
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CurhatoWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val provider = CurhatoWidgetProvider()
            ids.forEach { id -> manager.updateAppWidget(id, provider.views(context)) }
        }
    }
}
