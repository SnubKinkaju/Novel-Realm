package com.novelrealm.mobile.ui.profile

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.ui.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

@RunWith(AndroidJUnit4::class)
class ProfileScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anAccountThatFailedToLoadShowsWhyAndRetries() {
        var retries = 0
        composeRule.setContent {
            NovelRealmTheme {
                AccountContent(state = ProfileUiState(error = UNREACHABLE), onRetry = { retries++ }) { user ->
                    Text(user.pseudo)
                }
            }
        }

        composeRule.onNodeWithText(UNREACHABLE).assertExists()
        composeRule.onNodeWithText("Réessayer").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun aLoadedAccountShowsTheContent() {
        composeRule.setContent {
            NovelRealmTheme {
                AccountContent(state = ProfileUiState(user = UserDto(1, "Lia", "lia@example.org")), onRetry = {}) {
                    Text(it.pseudo)
                }
            }
        }

        composeRule.onNodeWithText("Lia").assertExists()
    }
}
