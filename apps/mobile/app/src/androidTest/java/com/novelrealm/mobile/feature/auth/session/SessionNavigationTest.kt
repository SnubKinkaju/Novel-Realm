package com.novelrealm.mobile.feature.auth.session

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Rule
import org.junit.Test

private const val FIRST_ACCOUNT = 7L
private const val SECOND_ACCOUNT = 8L

class SessionNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private val account = mutableStateOf<Long?>(FIRST_ACCOUNT)

    @Test
    fun theSameAccountReturnsToTheProtectedChapterAfterRecreation() {
        val restoration = show()
        compose.onNodeWithText("Ouvrir").performClick()
        compose.runOnIdle { account.value = null }
        compose.onNodeWithText("Connexion").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { account.value = FIRST_ACCOUNT }
        compose.onNodeWithText("Chapitre 12").assertIsDisplayed()
    }

    @Test
    fun switchingAccountOrSigningOutExplicitlyStartsAtTheLibrary() {
        show()
        compose.onNodeWithText("Ouvrir").performClick()
        compose.onNodeWithText("Chapitre 12").assertIsDisplayed()
        compose.runOnIdle { account.value = null }
        compose.onNodeWithText("Connexion").assertIsDisplayed()
        compose.runOnIdle { account.value = SECOND_ACCOUNT }

        compose.onNodeWithText("Ouvrir").assertIsDisplayed().performClick()
        compose.onNodeWithText("Se déconnecter").performClick()
        compose.onNodeWithText("Connexion").assertIsDisplayed()
        compose.runOnIdle { account.value = SECOND_ACCOUNT }
        compose.onNodeWithText("Ouvrir").assertIsDisplayed()
    }

    private fun show(): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            NovelRealmTheme {
                SessionNavigation(
                    account.value != null,
                    account.value,
                    signedOut = { NrText(NrTextRole.Title, "Connexion") },
                ) { discard ->
                    val nav = rememberNavController()
                    NavHost(nav, startDestination = "library") {
                        composable("library") { NrButton(NrButtonSpec("Ouvrir"), { nav.navigate("chapter/12") }) }
                        composable("chapter/{id}") { entry ->
                            Column {
                                NrText(NrTextRole.Title, "Chapitre ${entry.arguments?.getString("id")}")
                                NrButton(NrButtonSpec("Se déconnecter"), {
                                    discard()
                                    account.value = null
                                })
                            }
                        }
                    }
                }
            }
        }

        return restoration
    }
}
