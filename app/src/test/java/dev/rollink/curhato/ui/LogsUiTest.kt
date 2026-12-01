package dev.rollink.curhato.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LogsUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun `crash reports are listed and readable`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(context.filesDir, "crashes").apply { mkdirs() }
        File(dir, "crash-1764580000000.txt").writeText(
            "thread=main\ntime=1764580000000\njava.lang.IllegalStateException: contoh\n\tat dev.rollink.curhato.MainActivity.onCreate(MainActivity.kt:42)",
        )

        compose.setContent {
            CurhatoTheme(ThemeMode.DARK) {
                Box(Modifier.fillMaxSize().background(Obsidian)) {
                    LogsContent(onClose = {})
                }
            }
        }

        compose.onNodeWithText("Log & crash").assertIsDisplayed()
        compose.onNodeWithText("KB · lihat", substring = true).assertIsDisplayed()

        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/reports/ui").apply { mkdirs() }
        File(out, "logs-dark.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
