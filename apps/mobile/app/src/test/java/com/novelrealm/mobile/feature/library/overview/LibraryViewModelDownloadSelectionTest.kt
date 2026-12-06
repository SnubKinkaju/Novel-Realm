package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.data.download.DownloadedFilter
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.NoLibrarySnapshots
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** Novels 1 to 5 in one tab, with downloads on 1 and 3 only: the « Téléchargés » filter hides 2, 4 and 5. */
class LibraryViewModelDownloadSelectionTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()
    private val progress = FakeChapterProgressApi()
    private val counts = mapOf(1L to 2, 3L to 1)
    private val model by lazy {
        val browse = LibraryBrowseRepository(api, api, api, api::resume)

        LibraryViewModel(browse, ShelfFilingRepository(api, api, api, FakeCategoryApi()),
            LibraryDisplayStore(InMemorySharedPreferences()), NoLibrarySnapshots,
            LibraryRepository(FakeLibraryEntryApi()), ProgressRepository(progress))
    }

    private val state get() = model.uiState.value

    private fun show(downloads: LibraryDownloadUiState) = model.onAction(LibraryAction.ShowDownloads(downloads))

    private fun loaded(downloads: LibraryDownloadUiState = LibraryDownloadUiState(counts,
        DownloadedFilter.INCLUDE)) {
        show(downloads)
        api.pages = listOf((1L..5L).map {
            LibraryItemResponse("date", emptyList(), "member", followedNovel(it), 0, ReadingStatus.READING, 2)
        })

        model.onAction(LibraryAction.Refresh)
    }

    private fun selectAll() {
        model.onAction(LibraryAction.Select(1))
        model.onAction(LibraryAction.SelectScope(invert = false))
    }

    private fun ids(items: List<LibraryItemResponse>) = items.map { it.novel.id }

    @Test
    fun selectAllWithTheDownloadedFilterSelectsOnlyTheNovelsTheGridShows() = runTest {
        loaded()
        selectAll()

        assertEquals(listOf(1L, 3L), ids(state.visibleItems))
        assertEquals(setOf(1L, 3L), state.selection)
        assertEquals(listOf(1L, 3L), ids(state.selectedItems))
    }

    @Test
    fun selectAllInTheDownloadedOnlyModeSelectsOnlyTheDownloadedNovels() = runTest {
        loaded(LibraryDownloadUiState(counts, downloadedOnly = true))
        selectAll()

        assertEquals(setOf(1L, 3L), state.selection)
    }

    @Test
    fun invertAndRangeSkipTheHiddenNovels() = runTest {
        loaded()
        model.onAction(LibraryAction.Select(1))
        model.onAction(LibraryAction.SelectScope(invert = true))
        assertEquals(setOf(3L), state.selection)

        model.onAction(LibraryAction.Select(1, range = true))
        assertEquals(setOf(1L, 3L), state.selection)
    }

    @Test
    fun markReadAndUnreadWriteOnlyTheShownNovels() = runTest {
        val asked = mutableListOf<Long>()
        progress.onNovelProgress = { asked += it; listOf(ChapterProgressResponse(it * 10, true, "date", 100)) }
        progress.onSetReadBatch = { emptyList() }
        loaded()
        selectAll()
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(state.selection.toList(), true)))
        assertEquals(listOf(listOf(1L, 3L)), api.markBatches)

        selectAll()
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(state.selection.toList(), false)))
        assertEquals(listOf(1L, 3L), asked)
    }

    @Test
    fun removingTheShownSelectionEndsTheSelection() = runTest {
        loaded()
        selectAll()

        val targets = state.selectedItems.map { SelectedEntryRequest(it.membershipVersion, it.novel.id) }
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(targets)))

        assertEquals(listOf(1L, 3L), api.removed?.propertyEntries?.map { it.novelId })
        assertEquals(emptySet<Long>(), state.selection)
        assertFalse(state.selecting)
    }

    @Test
    fun aNovelWhoseDownloadsAreDeletedLeavesTheGridAndTheSelection() = runTest {
        loaded()
        selectAll()
        show(LibraryDownloadUiState(mapOf(1L to 2), DownloadedFilter.INCLUDE))

        assertEquals(listOf(1L), ids(state.visibleItems))
        assertEquals(setOf(1L), state.selection)
    }

    @Test
    fun aNovelDownloadedDuringASelectionShowsUpUnselected() = runTest {
        loaded()
        selectAll()
        show(LibraryDownloadUiState(counts + (2L to 1), DownloadedFilter.INCLUDE))

        assertEquals(listOf(1L, 2L, 3L), ids(state.visibleItems))
        assertEquals(setOf(1L, 3L), state.selection)
    }
}
