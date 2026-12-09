package dev.rollink.curhato.ui

import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import dev.rollink.curhato.Screen
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.Conversation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * TalkBack only announces "button" when the clickable exposes a role. These
 * assertions fail if a component drops back to a bare Modifier.clickable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccessibilityRoleTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test
    fun `gradient button exposes the button role`() {
        compose.setContent { CurhatoTheme { GradientButton(text = "Masuk", onClick = {}) } }
        compose.onNodeWithText("Masuk").assert(isButton)
    }

    @Test
    fun `icon button exposes the button role`() {
        compose.setContent { CurhatoTheme { AuroraIconButton(Icons.Outlined.Refresh, "Muat ulang", {}) } }
        compose.onNodeWithContentDescription("Muat ulang").assert(isButton)
    }

    @Test
    fun `conversation card exposes the button role`() {
        compose.setContent {
            CurhatoTheme {
                HomeScreen(
                    state = UiState(
                        booting = false,
                        screen = Screen.HOME,
                        token = "test",
                        conversations = listOf(
                            Conversation(
                                id = "c1",
                                sandboxStatus = "FINISHED",
                                executionStatus = "FINISHED",
                                title = "sunoapi.org",
                                updatedAt = "2026-12-01T08:00:00Z",
                                selectedRepository = "rollinkxx/curhato-android",
                                selectedBranch = "main",
                            ),
                        ),
                    ),
                    onOpen = {},
                    onNew = {},
                    onSettings = {},
                    onRefresh = {},
                    onSearch = {},
                )
            }
        }
        compose.onNodeWithText("sunoapi.org").assert(isButton)
    }
}
