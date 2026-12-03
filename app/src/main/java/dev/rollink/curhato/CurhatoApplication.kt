package dev.rollink.curhato

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.rollink.curhato.service.CatchUpWorker
import dev.rollink.curhato.service.Notifications
import dev.rollink.curhato.util.CrashLogger
import java.util.concurrent.TimeUnit

class CurhatoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    foreground = true
                    Notifications.clearEvents(this@CurhatoApplication)
                }

                override fun onStop(owner: LifecycleOwner) {
                    foreground = false
                }
            },
        )
        val request = PeriodicWorkRequestBuilder<CatchUpWorker>(15, TimeUnit.MINUTES).build()
        runCatching {
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "curhato-catchup",
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }
    }

    companion object {
        @Volatile
        var foreground: Boolean = true
    }
}
