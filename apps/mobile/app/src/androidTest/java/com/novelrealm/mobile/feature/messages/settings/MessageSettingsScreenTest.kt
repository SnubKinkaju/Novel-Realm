package com.novelrealm.mobile.feature.messages.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.client.api.MessagingSettingsApi
import com.novelrealm.client.model.EffectiveAudience
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.client.model.MessagingSettingsResponse
import com.novelrealm.mobile.core.data.messages.MessagingSettingsRepository
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MessageSettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun inheritedAudienceAndFailedReceiptUpdatesKeepTheirRetryPath() {
        val initial = MessagingSettingsResponse(EffectiveAudience.FOLLOWERS, true, true, null)
        val saving = CompletableDeferred<MessagingSettingsResponse>()
        var reads = 0
        var patch: MessagingSettingsRequest? = null
        val api = object : MessagingSettingsApi {
            override suspend fun settings(): MessagingSettingsResponse {
                reads++

                return initial
            }

            override suspend fun update(messagingSettingsRequest: MessagingSettingsRequest): MessagingSettingsResponse {
                patch = messagingSettingsRequest

                return saving.await()
            }
        }

        val model = MessageSettingsViewModel(MessagingSettingsRepository(api))
        compose.setContent {
            NovelRealmTheme {
                MessageSettingsScreen(MessageSettingsNavigation {}, viewModel = model)
            }
        }

        compose.onNodeWithText("Vos abonnés · profil privé").assertIsDisplayed()
        compose.onNodeWithText("Qui peut vous écrire").assertIsEnabled()
        compose.onNodeWithText("Confirmations de lecture").performClick()
        compose.onNodeWithText("Confirmations de lecture").assertIsNotEnabled()
        compose.onNodeWithText("Qui peut vous écrire").assertIsNotEnabled()
        compose.runOnIdle { saving.completeExceptionally(IOException("disconnected")) }
        compose.onNodeWithText("Réessayer").assertIsDisplayed().performClick()
        compose.onNodeWithText("Confirmations de lecture").assertIsEnabled()
        compose.onNodeWithText("Qui peut vous écrire").performClick()
        compose.onNodeWithText("Tout le monde").assertIsDisplayed()
        assertEquals(MessagingSettingsRequest(readReceipts = false), patch)
        assertEquals(2, reads)
    }
}
