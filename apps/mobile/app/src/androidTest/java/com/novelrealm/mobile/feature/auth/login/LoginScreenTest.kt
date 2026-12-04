package com.novelrealm.mobile.feature.auth.login

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val EMAIL = "lectrice@example.com"
private const val PASSWORD = "motdepasse"
private const val SUBMIT_LABEL = "Se connecter"
private const val EXPIRED_NOTICE = "Ta session a expiré. Reconnecte-toi pour continuer."

@RunWith(AndroidJUnit4::class)
class LoginScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theButtonSubmitsTheCredentialsOnceBothAreTyped() {
        val actions = mutableListOf<LoginAction>()
        showLoginContent(LoginUiState(), onAction = { actions += it })
        composeRule.onNodeWithText(SUBMIT_LABEL).assertIsNotEnabled()

        composeRule.onNodeWithText("Email").performTextInput(EMAIL)
        composeRule.onNodeWithText("Mot de passe").performTextInput(PASSWORD)
        composeRule.onNodeWithText(SUBMIT_LABEL).assertIsEnabled().performClick()

        assertEquals(listOf(LoginAction.Submit(EMAIL, PASSWORD)), actions)
    }

    @Test
    fun anExpiredSessionIsExplained() {
        showLoginContent(LoginUiState(sessionExpired = true))

        composeRule.onNodeWithText(EXPIRED_NOTICE).assertExists()
    }

    @Test
    fun anErrorReplacesTheExpiryNotice() {
        showLoginContent(LoginUiState(error = "Email ou mot de passe incorrect.", sessionExpired = true))

        composeRule.onNodeWithText("Email ou mot de passe incorrect.").assertExists()
        composeRule.onNodeWithText(EXPIRED_NOTICE).assertDoesNotExist()
    }

    private fun showLoginContent(uiState: LoginUiState, onAction: (LoginAction) -> Unit = {}) {
        composeRule.setContent {
            NovelRealmTheme {
                LoginContent(uiState = uiState, onAction = onAction)
            }
        }
    }
}
