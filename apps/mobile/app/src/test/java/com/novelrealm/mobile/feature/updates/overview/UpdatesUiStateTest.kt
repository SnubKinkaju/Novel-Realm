package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.data.download.ChapterDownloadStatus
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesUiStateTest {

    private fun update(id: Long, read: Boolean = false, bookmarked: Boolean = false) = UpdateEntryResponse(
        chapterId = id, chapterNumber = id.toInt(), chapterTitle = "", novelId = 1L, novelTitle = "Roman",
        novelCoverImageUrl = null, read = read, bookmarked = bookmarked, scrollPosition = 0,
        publishedAt = "2026-12-05T10:00:00Z")

    @Test
    fun theDownloadedOnlyModeKeepsOnlyTheChaptersOnTheDevice() {
        val state = UpdatesUiState(listOf(update(1L), update(2L)),
            statuses = mapOf(2L to ChapterDownloadStatus.Downloaded), downloadedOnly = true)

        assertEquals(listOf(2L), state.visible.map { it.chapterId })
    }

    @Test
    fun theSelectionOffersOnlyWhatChangesSomethingAsMihonsActionMenu() {
        val state = UpdatesUiState(listOf(update(1L, read = true, bookmarked = true), update(2L)),
            statuses = mapOf(1L to ChapterDownloadStatus.Downloaded), selection = setOf(1L))

        assertEquals(UpdatesSelectionSummary(bookmark = false, removeBookmark = true, markRead = false,
            markUnread = true, download = false, delete = true), state.selectionSummary())
    }

    @Test
    fun aRetryShowsTheLoadingScreenInsteadOfTheError() {
        val state = UpdatesUiState(error = UiText.Raw("Server failure")).reloading(pull = true)

        assertTrue(state.isLoading)
        assertEquals(false, state.refreshing)
    }

    @Test
    fun aFailureKeepsTheUpdatesShownAndSaysSoInASnackbar() {
        val message = UiText.Resource(R.string.error_network_unreachable_message)
        val shown = UpdatesUiState(listOf(update(1L)), refreshing = true).failed(message)
        val empty = UpdatesUiState().failed(message)

        assertEquals(listOf(message), shown.notices.map { it.message })
        assertNull(shown.error)
        assertEquals(message, empty.error)
        assertEquals(emptyList<Any>(), empty.notices)
    }

    @Test
    fun aDownloadOfAnotherChapterLeavesTheRowsAsTheyWere() {
        val state = UpdatesUiState(listOf(update(1L))).withItems(emptyList(), ZoneOffset.UTC)
        val ticked = state.copy(statuses = mapOf(9L to ChapterDownloadStatus.Downloaded))
            .withItems(state.items, ZoneOffset.UTC)

        assertSame(state.items, ticked.items)
    }
}
