package com.novelrealm.mobile.ui.auth

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novelrealm.mobile.ui.theme.NovelRealmTheme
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
        var submitted: Pair<String, String>? = null
        var acknowledgedExpiries = 0
        showLoginScreen(
            AuthFormState(),
            LoginActions(
                onSubmit = { email, password -> submitted = email to password },
                onSwitchToRegister = {},
                onAcknowledgeExpiry = { acknowledgedExpiries++ },
            ),
        )

        composeRule.onNodeWithText(SUBMIT_LABEL).assertIsNotEnabled()

        composeRule.onNodeWithText("Email").performTextInput(EMAIL)
        composeRule.onNodeWithText("Mot de passe").performTextInput(PASSWORD)
        composeRule.onNodeWithText(SUBMIT_LABEL).assertIsEnabled().performClick()

        assertEquals(EMAIL to PASSWORD, submitted)
        assertEquals(1, acknowledgedExpiries)
    }

    @Test
    fun anExpiredSessionIsExplained() {
        val actions = LoginActions(onSubmit = { _, _ -> }, onSwitchToRegister = {})
        showLoginScreen(AuthFormState(), actions, sessionExpired = true)

        composeRule.onNodeWithText(EXPIRED_NOTICE).assertExists()
    }

    @Test
    fun anErrorReplacesTheExpiryNotice() {
        val actions = LoginActions(onSubmit = { _, _ -> }, onSwitchToRegister = {})
        showLoginScreen(AuthFormState(error = "Email ou mot de passe incorrect."), actions, sessionExpired = true)

        composeRule.onNodeWithText("Email ou mot de passe incorrect.").assertExists()
        composeRule.onNodeWithText(EXPIRED_NOTICE).assertDoesNotExist()
    }

    private fun showLoginScreen(form: AuthFormState, actions: LoginActions, sessionExpired: Boolean = false) {
        composeRule.setContent {
            NovelRealmTheme {
                LoginScreen(form = form, actions = actions, sessionExpired = sessionExpired)
            }
        }
    }
}
