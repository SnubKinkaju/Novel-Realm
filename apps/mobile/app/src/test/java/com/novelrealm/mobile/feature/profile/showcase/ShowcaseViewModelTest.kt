package com.novelrealm.mobile.feature.profile.showcase

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.mobile.core.data.account.MEMBER_ID
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ShowcaseViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun restoredSelectionKeepsPublishedBooksAndSavesOnlyTheShowcaseAfterRetry() = runTest {
        val api = MemberApiFixture()
        val published = ShowcaseNovelResponse("M. Han", null, 9, "The crossing")
        api.showcase = listOf(published)

        val library = FakeLibraryEntryApi().apply {
            onList = { (1L..4L).map { libraryEntry(followedNovel(it)) } }
        }

        val handle = SavedStateHandle(mapOf("userId" to MEMBER_ID, "chosen" to longArrayOf(9, 2, 77)))
        val page = ShowcaseViewModel(handle, api.members, LibraryRepository(library))
        assertEquals(listOf(9L, 2L), page.uiState.value.selected)
        assertEquals(published, page.uiState.value.books?.first())

        page.onAction(ShowcaseAction.Toggle(3))
        page.onAction(ShowcaseAction.Toggle(4))

        val expected = SocialPreferencesRequest(showcaseNovelIds = listOf(9L, 2L, 3L))
        api.preferenceFailure = IOException("offline")
        page.onAction(ShowcaseAction.Save)
        assertFalse(page.uiState.value.saved)
        assertEquals(expected.showcaseNovelIds, page.uiState.value.selected)

        api.preferenceFailure = null
        page.onAction(ShowcaseAction.Save)
        assertTrue(page.uiState.value.saved)
        assertEquals(listOf(expected, expected), api.preferenceWrites)
    }

    @Test
    fun aNovelReplacesAChosenOneAtItsRankAndNothingElseMoves() {
        assertEquals(listOf(9L, 5L, 3L), listOf(9L, 2L, 3L).replacing(outgoing = 2, incoming = 5))
        assertEquals(listOf(9L, 2L, 3L), listOf(9L, 2L, 3L).replacing(outgoing = 4, incoming = 5))
        assertEquals(listOf(9L, 2L, 3L), listOf(9L, 2L, 3L).replacing(outgoing = 2, incoming = 3))
    }

    @Test
    fun theShelfIsFullAtThreeAndListsTheChosenInTheirOrder() {
        val books = (1L..4L).map { ShowcaseNovelResponse("Mira", null, it, "Roman $it") }
        val state = ShowcaseUiState(books, selected = listOf(3L, 1L, 4L))

        assertTrue(state.full)
        assertEquals(listOf(3L, 1L, 4L), state.chosen.map { it.id })
        assertFalse(state.copy(selected = listOf(3L)).full)
    }
}
