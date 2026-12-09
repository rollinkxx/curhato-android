package dev.rollink.curhato

import android.Manifest
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import java.io.File
import java.io.FileOutputStream
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Signs in against the real OpenHands API. The token is pushed to the device by the
 * CI job and read through the shell, so it never appears in instrumentation arguments
 * or the UTP log. Without the file the test is skipped, which keeps fork PRs green.
 */
@RunWith(AndroidJUnit4::class)
class LoginE2ETest {
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun token(): String? = runCatching {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("cat /data/local/tmp/oh-token")
            .use { ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText().trim() }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    @Test
    fun signsInAndLandsOnHome() {
        val token = token()
        assumeTrue("OH_TEST_TOKEN not provided", token != null)

        rule.onNodeWithText("Access token").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput(token!!)
        rule.onNodeWithText("Masuk").performClick()

        // The auth screen disappears once /api/v1/users/me accepts the token.
        rule.waitUntil(timeoutMillis = 120_000) {
            rule.onAllNodesWithText("Masuk").fetchSemanticsNodes().isEmpty()
        }
        rule.waitUntil(timeoutMillis = 120_000) {
            rule.onAllNodesWithText("Cari percakapan").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Percakapan baru").assertExists()

        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOfNotNull(context.getExternalFilesDir(null), context.filesDir).forEach { dir ->
            runCatching {
                FileOutputStream(File(dir, "curhato-e2e-home.png")).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
    }
}
