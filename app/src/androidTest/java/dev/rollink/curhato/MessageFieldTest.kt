package dev.rollink.curhato

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.rollink.curhato.ui.CurhatoTheme
import dev.rollink.curhato.ui.MessageField
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MessageFieldTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun enterAddsNewlineAndDoesNotSend() {
        var value by mutableStateOf("")
        var sends = 0
        rule.setContent {
            CurhatoTheme {
                MessageField(
                    value = value,
                    onValueChange = { value = it },
                    onSend = { sends++ },
                    enabled = true,
                    placeholder = "Pesan",
                    modifier = Modifier.testTag("message"),
                )
            }
        }
        rule.onNodeWithTag("message").performTextInput("baris 1")
        rule.onNodeWithTag("message").performKeyInput { pressKey(Key.Enter) }
        rule.onNodeWithTag("message").performTextInput("baris 2")
        rule.runOnIdle {
            assertEquals("baris 1\nbaris 2", value)
            assertEquals(0, sends)
        }
    }
}
