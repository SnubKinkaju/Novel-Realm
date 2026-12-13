package com.novelrealm.mobile.feature.auth.session

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test

private const val FIRST_ACCOUNT = 7L
private const val SECOND_ACCOUNT = 8L

@Serializable
private data object LibraryKey : NavKey

@Serializable
private data class ChapterKey(val id: Long) : NavKey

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
        compose.onNodeWithText(text(R.string.account_sign_out_label)).performClick()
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
                    val nav = rememberRouteStack(LibraryKey)
                    val provider = remember(nav) {
                        entryProvider<NavKey> {
                            entry<LibraryKey> { NrButton(NrButtonSpec("Ouvrir"), { nav.push(ChapterKey(12)) }) }
                            entry<ChapterKey> { chapter ->
                                Column {
                                    NrText(NrTextRole.Title, "Chapitre ${chapter.id}")
                                    NrButton(NrButtonSpec(text(R.string.account_sign_out_label)), {
                                        discard()
                                        account.value = null
                                    })
                                }
                            }
                        }
                    }

                    NavDisplay(rememberRouteEntries(nav.places, nav.entries, provider), onBack = { nav.pop() })
                }
            }
        }

        return restoration
    }
}

private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
