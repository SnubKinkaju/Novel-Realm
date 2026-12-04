package com.novelrealm.mobile.feature.profile.overview

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."
private const val RETRY = "Réessayer"

@RunWith(AndroidJUnit4::class)
class AccountPlaceholderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anAccountThatFailedToLoadShowsWhyAndRetries() {
        var retries = 0
        composeRule.setContent {
            NovelRealmTheme {
                AccountPlaceholder(error = UNREACHABLE, onRetry = { retries++ })
            }
        }

        composeRule.onNodeWithText(UNREACHABLE).assertExists()
        composeRule.onNodeWithText(RETRY).performClick()

        assertEquals(1, retries)
    }

    @Test
    fun anAccountStillLoadingOffersNoRetry() {
        composeRule.setContent {
            NovelRealmTheme {
                AccountPlaceholder(error = null, onRetry = {})
            }
        }

        composeRule.onNodeWithText(RETRY).assertDoesNotExist()
    }
}
