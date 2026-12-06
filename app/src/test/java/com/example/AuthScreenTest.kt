package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.ArcadePulseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `auth screen renders branding and google sign in button`() {
        composeTestRule.setContent {
            ArcadePulseTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    enableAutoSignIn = false
                )
            }
        }

        composeTestRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("ArcadePulse").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button")
            .assertIsDisplayed()
            .assertIsEnabled()
        composeTestRule.onNodeWithTag("auth_error_card").assertDoesNotExist()
    }

    @Test
    fun `auth screen displays inline error card when error is present`() {
        composeTestRule.setContent {
            ArcadePulseTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    enableAutoSignIn = false,
                    initialErrorMessage = "Falha ao autenticar com Google."
                )
            }
        }

        composeTestRule.onNodeWithTag("auth_error_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Falha ao autenticar com Google.").assertIsDisplayed()
    }
}
