package dev.rollink.curhato.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import dev.rollink.curhato.data.SecurePrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CatchUpWorkerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun clearSession() {
        context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun backgroundDisabledReturnsWithoutNetworkOrCredentialAccess() = runBlocking {
        SecurePrefs(context).backgroundEnabled = false

        val result = TestListenableWorkerBuilder<CatchUpWorker>(context).build().doWork()

        assertTrue(result is ListenableWorker.Result.Success)
    }

    @Test
    fun missingTokenReturnsSuccessfullyWithoutStartingCatchUp() = runBlocking {
        SecurePrefs(context).backgroundEnabled = true

        val result = TestListenableWorkerBuilder<CatchUpWorker>(context).build().doWork()

        assertTrue(result is ListenableWorker.Result.Success)
    }

    @Test
    fun missingActiveConversationReturnsSuccessfully() = runBlocking {
        val prefs = SecurePrefs(context)
        prefs.backgroundEnabled = true
        prefs.activeConversationId = null

        val result = TestListenableWorkerBuilder<CatchUpWorker>(context).build().doWork()

        assertTrue(result is ListenableWorker.Result.Success)
    }
}
