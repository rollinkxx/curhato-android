package dev.rollink.curhato

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun loginScreenRendersAndScreenshotIsSaved() {
        rule.onNodeWithText("Curhato").assertExists()
        rule.onNodeWithText("ACCESS TOKEN").assertExists()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = rule.activity.getExternalFilesDir(null) ?: rule.activity.cacheDir
        FileOutputStream(File(dir, "curhato-login.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
