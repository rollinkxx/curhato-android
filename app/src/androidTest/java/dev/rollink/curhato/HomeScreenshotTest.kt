package dev.rollink.curhato

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rollink.curhato.data.Conversation
import dev.rollink.curhato.ui.CurhatoTheme
import dev.rollink.curhato.ui.HomeScreen
import dev.rollink.curhato.ui.Obsidian
import dev.rollink.curhato.ui.OfflineBanner
import dev.rollink.curhato.ui.ThemeMode
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Renders the real Home screen on an emulator; CI pulls the PNGs as artifacts. */
@RunWith(AndroidJUnit4::class)
class HomeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private fun conversation(id: String, title: String) = Conversation(
        id = id,
        sandboxStatus = "FINISHED",
        executionStatus = "FINISHED",
        title = title,
        updatedAt = "2026-12-01T08:00:00Z",
        selectedRepository = "rollinkxx/curhato-android",
        selectedBranch = "main",
    )

    private fun state(offline: Boolean) = UiState(
        booting = false,
        screen = Screen.HOME,
        token = "instrumented",
        conversations = listOf(conversation("c1", "sunoapi.org"), conversation("c2", "Aplikasi Curhato")),
        offline = offline,
    )

    private fun render(offline: Boolean, mode: ThemeMode, name: String) {
        rule.setContent {
            CurhatoTheme(mode) {
                Box(Modifier.fillMaxSize().background(Obsidian)) {
                    Column(Modifier.fillMaxSize()) {
                        if (offline) OfflineBanner()
                        HomeScreen(
                            state = state(offline),
                            onOpen = {},
                            onNew = {},
                            onSettings = {},
                            onRefresh = {},
                            onSearch = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Write to every location CI can read: external storage for `adb pull` and the
        // internal files dir for `adb exec-out run-as`, since getExternalFilesDir can be
        // null on emulators without mounted external storage.
        listOfNotNull(context.getExternalFilesDir(null), context.filesDir).forEach { dir ->
            runCatching {
                FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test
    fun homeLightOnline() = render(offline = false, mode = ThemeMode.LIGHT, name = "curhato-home-light-online")

    @Test
    fun homeLightOffline() = render(offline = true, mode = ThemeMode.LIGHT, name = "curhato-home-light-offline")

    @Test
    fun homeDarkOnline() = render(offline = false, mode = ThemeMode.DARK, name = "curhato-home-dark-online")
}
