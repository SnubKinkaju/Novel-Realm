package com.novelrealm.mobile.feature.profile.overview

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.network.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountFeedbackTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun anAccountThatFailedToLoadShowsWhyAndRetries() {
        var retries = 0
        val error = ApiResult.Error(503, "Service indisponible")
        composeRule.setContent {
            NovelRealmTheme {
                NrScreen(NrFrame.Detail(), accountFeedback(error, false, online = true) { retries++ }) {}
            }
        }

        composeRule.onNodeWithText(error.message).assertExists()
        composeRule.onNodeWithText("Réessayer").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun anAccountStillLoadingOffersNoRetry() {
        composeRule.setContent {
            NovelRealmTheme { NrScreen(NrFrame.Detail(), accountFeedback(null, false, online = true) {}) {} }
        }

        composeRule.onNodeWithText("Réessayer").assertDoesNotExist()
    }
}
