package dev.rollink.curhato.util

import android.content.Context
import android.util.Log
import java.io.File

object CrashLogger {
    private const val MAX_REPORTS = 20

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val dir = File(context.applicationContext.filesDir, "crashes").apply { mkdirs() }
                val report = buildString {
                    appendLine("thread=${thread.name}")
                    appendLine("time=${System.currentTimeMillis()}")
                    appendLine(redactToken(Log.getStackTraceString(throwable), null))
                }
                File(dir, "crash-${System.currentTimeMillis()}.txt").writeText(report)
                dir.listFiles()?.sortedByDescending { it.name }?.drop(MAX_REPORTS)?.forEach { it.delete() }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
