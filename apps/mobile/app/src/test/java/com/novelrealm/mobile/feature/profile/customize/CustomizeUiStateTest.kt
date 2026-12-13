package com.novelrealm.mobile.feature.profile.customize

import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.client.model.SocialPreferencesResponse
import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val SERVER = SocialPreferencesResponse(accent = "azure", pinnedPostId = null, privateProfile = false,
    shareLibrary = true, sharedShelfIds = emptyList(), showComments = true, showStats = false,
    showcaseNovelIds = emptyList(), spoilers = SpoilerMode.READING)

class CustomizeUiStateTest {
    @Test
    fun eachSwitchSaysWhoSeesTheTab() {
        assertEquals(R.string.profile_audience_only_you, audienceLabel(shown = false, privateProfile = false))
        assertEquals(R.string.profile_audience_only_you, audienceLabel(shown = false, privateProfile = true))
        assertEquals(R.string.profile_audience_all_members, audienceLabel(shown = true, privateProfile = false))
        assertEquals(R.string.profile_audience_followers, audienceLabel(shown = true, privateProfile = true))
    }

    @Test
    fun anUntouchedDraftHasNothingToSave() {
        val state = CustomizeUiState(SERVER, CustomizeDraft.of(SERVER))

        assertNull(state.changes)
        assertFalse(state.dirty)
    }

    @Test
    fun theSaveSendsOnlyWhatChangedAndTheAutomaticColourAsAnEmptyName() {
        val draft = CustomizeDraft.of(SERVER).apply(CustomizeAction.SetAccent(null))
            .apply(CustomizeAction.ShareLibrary(false))

        assertEquals(SocialPreferencesRequest(accent = "", shareLibrary = false), draft.patch(SERVER))
    }

    @Test
    fun aChoiceTurnedBackToTheServersLeavesNothingToSave() {
        val draft = CustomizeDraft.of(SERVER).apply(CustomizeAction.ShowStats(true))
            .apply(CustomizeAction.ShowStats(false))

        assertNull(draft.patch(SERVER))
        assertTrue(CustomizeUiState(SERVER, draft.apply(CustomizeAction.ShowComments(false))).dirty)
    }

    @Test
    fun aReloadKeepsTheOwnersChoicesAndTakesTheServersForTheOthers() {
        val old = CustomizeDraft.of(SERVER)
        val fresh = old.copy(shareLibrary = false, showStats = true)
        val draft = old.copy(accent = "violet", showStats = true)

        assertEquals(CustomizeDraft("violet", true, true, false), draft.rebase(old, fresh))
    }
}
