package dev.rollink.curhato

import android.Manifest
import android.graphics.Bitmap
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
 * Signs in against the real OpenHands API. The CI job drops the token at
 * /data/local/tmp/oh-token before the run, so it never reaches instrumentation
 * arguments or the UTP log. Without the file the test is skipped, which keeps
 * fork PRs green.
 */
@RunWith(AndroidJUnit4::class)
class LoginE2ETest {
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun token(): String? = runCatching {
        File("/data/local/tmp/oh-token").readText().trim()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun waitForText(text: String, timeoutMillis: Long = 60_000) {
        rule.waitUntil(timeoutMillis) {
            runCatching {
                rule.onNodeWithText(text).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun signsInAndLandsOnHome() {
        val token = token()
        assumeTrue("OH_TEST_TOKEN not provided", token != null)

        waitForText("ACCESS TOKEN")   // SectionLabel uppercases the text
        rule.onNode(hasSetTextAction()).performTextInput(token!!)
        rule.onNodeWithText("Masuk").performClick()

        // The auth screen goes away once /api/v1/users/me accepts the token.
        rule.waitUntil(timeoutMillis = 120_000) {
            rule.onAllNodesWithText("Masuk").fetchSemanticsNodes().isEmpty()
        }
        waitForText("PERCAKAPAN", timeoutMillis = 120_000)   // home header label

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
