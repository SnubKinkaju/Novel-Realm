package com.novelrealm.mobile.feature.settings.privacy

import com.novelrealm.client.api.MemberProfileApi
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.client.model.SocialPreferencesResponse
import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class PrivacyViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = LibraryScreenApiStub()
    private val filing = ShelfFilingRepository(api, api, api, FakeCategoryApi())
    private val users = userRepository(profileApi = FakeProfileApi().apply { onMe = { user(31, "River") } })
    private val initial = SocialPreferencesResponse(privateProfile = false, shareLibrary = false,
        sharedShelfIds = emptyList(), showcaseNovelIds = listOf(12L), showComments = false, showStats = false,
        accent = null, pinnedPostId = null, spoilers = SpoilerMode.READING)

    private fun members(handle: (SocialPreferencesRequest?) -> SocialPreferencesResponse): MemberRepository {
        val profiles = object : MemberProfileApi by unusedApi<MemberProfileApi>() {
            override suspend fun preferences() = handle(null)

            override suspend fun updatePreferences(socialPreferencesRequest: SocialPreferencesRequest) =
                handle(socialPreferencesRequest)
        }

        return MemberRepository(profiles, unusedApi())
    }

    @Test
    fun thePickerLoadsOwnedShelvesWithoutSharingThemOrChangingTheShowcase() = runTest {
        val calls = mutableListOf<SocialPreferencesRequest?>()
        val model = PrivacyViewModel(members { patch ->
            calls.add(patch)
            initial.copy(shareLibrary = patch?.shareLibrary == true,
                sharedShelfIds = patch?.sharedShelfIds.orEmpty())
        }, filing, users)

        model.onAction(PrivacyAction.Load(shelves = true))
        assertEquals(api.shelves, model.uiState.value.shelves)
        assertEquals(initial, model.uiState.value.preferences)

        val choose = SocialPreferencesRequest(shareLibrary = true, sharedShelfIds = listOf(api.shelves.first().id))
        model.onAction(PrivacyAction.Change(choose))
        assertEquals(listOf(null, choose), calls)
        assertEquals(initial.showcaseNovelIds, model.uiState.value.preferences?.showcaseNovelIds)
    }

    @Test
    fun anOfflineSavePreservesTheLastServerAudienceAndThePreviewTarget() = runTest {
        val offline = ApiResult.Error(null, "offline")
        val model = PrivacyViewModel(members {
            if (it == null) initial else throw IOException("offline")
        }, filing, users)

        model.onAction(PrivacyAction.Load())
        model.onAction(PrivacyAction.Change(SocialPreferencesRequest(privateProfile = true)))
        assertEquals(initial, model.uiState.value.preferences)
        assertEquals(31L, model.uiState.value.memberId)
        assertEquals(offline, model.uiState.value.error)
        assertFalse(model.uiState.value.savedShelves)

        model.onAction(PrivacyAction.Load())
        assertNull(model.uiState.value.error)
    }
}
