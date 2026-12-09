package dev.rollink.curhato

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginSmokeTest {
    // MainActivity asks for POST_NOTIFICATIONS in onStart; the system dialog pauses the
    // activity and the compose rule then finds no hierarchy. Grant it before launch.
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun loginScreenRendersAndScreenshotIsSaved() {
        rule.onNodeWithText("Curhato").assertExists()
        rule.onNodeWithText("ACCESS TOKEN").assertExists()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val activity = rule.activity
        val dir = activity.getExternalFilesDir(null) ?: activity.filesDir
        FileOutputStream(File(dir, "curhato-login.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
