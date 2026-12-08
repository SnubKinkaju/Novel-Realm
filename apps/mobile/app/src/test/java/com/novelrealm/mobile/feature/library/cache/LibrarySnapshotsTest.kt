package com.novelrealm.mobile.feature.library.cache

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshot
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshotStore
import com.novelrealm.mobile.core.data.library.display.LibraryTabSnapshot
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.feature.library.browse.libraryFeedback
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibrarySnapshotsTest {
    @get:Rule val folder = TemporaryFolder()
    private val fantasy = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3)
    private val sciFi = fantasy.copy(categoryId = 4, sort = LibraryBrowseSort.LAST_READ)
    private val summary = ShelfSummaryResponse(2, listOf(ShelfRowResponse(1, 3, "Fantasy", 0),
        ShelfRowResponse(1, 4, "SF", 1)), "order", 0, 0)

    private fun page(id: Long) = LibraryBrowseResponse(PageResponseLibraryItemResponse(listOf(
        LibraryItemResponse("date", emptyList(), "member", followedNovel(id), 0, ReadingStatus.READING, 3),
    ), 0, 30, 1, 1), 1, emptyMap())

    private val kept = LibrarySnapshot(summary, mapOf("3" to LibraryTabSnapshot(fantasy, page(1)),
        "4" to LibraryTabSnapshot(sciFi, page(2)), "9" to LibraryTabSnapshot(fantasy.copy(categoryId = 9), page(3))))

    @Test
    fun theLibraryOpensOnItsRememberedTabWithTheOthersReadyUnlessTheServerAnsweredFirst() {
        val opened = LibraryUiState(criteria = fantasy).openedOn(kept)
        val answered = LibraryUiState(criteria = fantasy, result = page(5)).openedOn(kept)

        assertEquals(listOf(1L), opened.items.map { it.novel.id })
        assertEquals(setOf("3", "4"), opened.tabPages.keys)
        assertEquals(NrPhase.Content, libraryFeedback(opened) {}.phase)
        assertEquals(5L, answered.result?.items?.content?.single()?.novel?.id)
    }

    @Test
    fun aTabKeptUnderOtherFiltersIsLeftOutAndTheOpenTabWaitsForAPageInItsOwnSort() {
        val unread = LibraryUiState(criteria = fantasy.copy(unread = true)).openedOn(kept)
        val resorted = LibraryUiState(criteria = fantasy.copy(descending = true)).openedOn(kept)

        assertEquals(emptySet<String>(), unread.tabPages.keys)
        assertEquals(NrPhase.Loading(), libraryFeedback(unread) {}.phase)
        assertEquals(emptyList<Long>(), resorted.items.map { it.novel.id })
        assertEquals(setOf("3", "4"), resorted.tabPages.keys)
    }

    @Test
    fun onlySettledFirstPagesOutsideASearchAreWorthKeeping() {
        val settled = LibraryUiState(criteria = fantasy).openedOn(kept)
        val more = settled.copy(tabPages = settled.tabPages +
            ("4" to LibraryTabPage(sciFi.copy(page = 1), page(2), emptyList())))

        assertEquals(setOf("3", "4"), settled.keptTabs().keys)
        assertEquals(setOf("3"), more.keptTabs().keys)
        assertEquals(emptySet<String>(), settled.copy(criteria = fantasy.copy(query = "Dune")).keptTabs().keys)
        assertEquals(emptySet<String>(), settled.copy(filingShelfId = 3).keptTabs().keys)
    }

    @Test
    fun aChangeToTheShelvesForgetsTheOtherTabsOnTheDeviceButASearchKeepsThem() = runTest {
        val store = LibrarySnapshotStore({ folder.root }, { 7 }, UnconfinedTestDispatcher())
        val state = MutableStateFlow(LibraryUiState(criteria = fantasy).openedOn(kept).copy(summary = summary))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            state.keepSnapshots(store, 7, null)
        }

        val browsing = state.value
        state.value = browsing.copy(criteria = fantasy.copy(query = "Dune"), tabPages = emptyMap())
        state.value = browsing.copy(tabPages = browsing.tabPages.filterKeys { it == "3" })

        val searched = store.read(7)?.tabs?.keys
        state.value = browsing
        state.value = browsing.keepingOnlyOpenTab()

        assertEquals(setOf("3", "4"), searched)
        assertEquals(setOf("3"), store.read(7)?.tabs?.keys)
    }
}
