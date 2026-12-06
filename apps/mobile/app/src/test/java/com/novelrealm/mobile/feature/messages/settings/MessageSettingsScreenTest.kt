package com.novelrealm.mobile.feature.messages.settings

import com.novelrealm.client.model.AudienceChoice
import com.novelrealm.client.model.EffectiveAudience
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.client.model.MessagingSettingsResponse
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MessageSettingsScreenTest {
    @Test
    fun aPrivateProfileWithNoChoiceShowsItsFollowersAsTheAudienceButOffersOnlyTheChoices() {
        var patch: MessagingSettingsRequest? = null
        val state = MessageSettingsUiState(MessagingSettingsResponse(effectiveAudience =
            EffectiveAudience.FOLLOWERS, pushPreviews = true, readReceipts = true, whoCanWrite = null),
            busy = false)
        val audience = messagePreferences(state) { patch = it }.items.first() as Preference.Choice<*>

        assertEquals("Vos abonnés · profil privé", audience.subtitle)
        assertEquals(listOf("FOLLOWERS", "EVERYONE", "FOLLOWING", "NOBODY"), audience.entries.keys.toList())

        @Suppress("UNCHECKED_CAST")
        val choose = (audience as Preference.Choice<String>).onChange
        choose("FOLLOWERS")
        assertNull(patch)
        choose("NOBODY")
        assertEquals(MessagingSettingsRequest(whoCanWrite = AudienceChoice.NOBODY), patch)
    }

    @Test
    fun theMessageRowsWaitForTheSettingsAndLockWhileTheyAreSaved() {
        val loading = messagePreferences(MessageSettingsUiState()) {}.items
        val saving = messagePreferences(MessageSettingsUiState(MessagingSettingsResponse(
            effectiveAudience = EffectiveAudience.EVERYONE, pushPreviews = true, readReceipts = false,
            whoCanWrite = AudienceChoice.EVERYONE), busy = true)) {}.items

        assertFalse(loading.any { it.visible })
        assertFalse((saving.last() as Preference.Switch).options.enabled)
        assertEquals("Tout le monde", saving.first().subtitle)
    }
}
