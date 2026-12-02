package dev.rollink.curhato.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.rollink.curhato.Screen
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.Conversation
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders real screens on the JVM. Layout bugs such as an overlay covering the
 * search field are invisible to logic tests, so these assertions plus the PNG
 * snapshots in build/reports/ui are the gate for UI changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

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
        token = "test-token",
        conversations = listOf(
            conversation("c1", "sunoapi.org"),
            conversation("c2", "Aplikasi Curhato"),
        ),
        offline = offline,
        previews = mapOf(
            "c1" to "❯ ./gradlew :app:assembleRelease",
            "c2" to "Agent selesai: rilis 0.7.6 disiapkan",
        ),
    )

    private fun home(offline: Boolean, mode: ThemeMode = ThemeMode.LIGHT) {
        compose.setContent {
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
    }

    private fun snapshot(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        view.draw(Canvas(bitmap))
        val dir = File("build/reports/ui").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `online home has no offline banner and keeps the search field visible`() {
        home(offline = false)

        compose.onNodeWithText("Offline — menampilkan data terakhir").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        compose.onNodeWithText("./gradlew :app:assembleRelease", substring = true).assertIsDisplayed()
        snapshot("home-light-online")
    }

    @Test
    fun `offline banner sits above the search field instead of covering it`() {
        home(offline = true)

        compose.onNodeWithText("Offline — menampilkan data terakhir").assertIsDisplayed()
        val banner = compose.onNodeWithText("Offline — menampilkan data terakhir").getUnclippedBoundsInRoot()
        val search = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()

        assertTrue(
            "banner bottom ${banner.bottom} must stay above search top ${search.top}",
            banner.bottom <= search.top,
        )
        snapshot("home-light-offline")
    }

    @Test
    fun `dark theme keeps the same layout`() {
        home(offline = false, mode = ThemeMode.DARK)

        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        snapshot("home-dark-online")
    }
}
