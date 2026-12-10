package dev.rollink.curhato.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AgentServiceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private var controller: org.robolectric.android.controller.ServiceController<AgentService>? = null

    @Before
    fun clearState() {
        context.getSharedPreferences("curhato.profile", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun destroyService() {
        controller?.let { runCatching { it.destroy() } }
        controller = null
    }

    @Test
    fun startsAsForegroundStickyServiceAndStopsWhenSessionTokenIsMissing() {
        val serviceController = Robolectric.buildService(
            AgentService::class.java,
            Intent(context, AgentService::class.java),
        ).create()
        controller = serviceController
        val service = serviceController.get()
        val started = service.onStartCommand(Intent(context, AgentService::class.java), 0, 1)

        assertEquals(Service.START_STICKY, started)
        assertNotNull(shadowOf(service).lastForegroundNotification)

        // The polling coroutine must close the service rather than keep an idle
        // foreground notification alive when there is no authenticated session.
        val deadline = System.currentTimeMillis() + 3_000L
        while (!shadowOf(controller!!.get()).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            Thread.sleep(25)
        }
        assertTrue("service should stop itself without a session token", shadowOf(controller!!.get()).isStoppedBySelf)
    }
}
