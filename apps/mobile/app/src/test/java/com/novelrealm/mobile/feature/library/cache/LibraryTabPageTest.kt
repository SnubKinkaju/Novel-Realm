package com.novelrealm.mobile.feature.library.cache

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.download.DownloadedFilter
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.overview.loadingCriteria
import com.novelrealm.mobile.feature.library.tabs.tabKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryTabPageTest {
    private val fantasy = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 9)
    private val shelf = LibraryCriteria(scope = ShelfScopeType.UNCATEGORIZED)

    private fun item(id: Long) =
        LibraryItemResponse("date", emptyList(), "member", followedNovel(id), 0, ReadingStatus.READING, 3)

    private fun page(vararg ids: Long): LibraryBrowseResponse {
        val rows = ids.map(::item)

        return LibraryBrowseResponse(PageResponseLibraryItemResponse(rows, 0, 30, rows.size.toLong(), 1),
            rows.size.toLong(), emptyMap())
    }

    private fun showing(criteria: LibraryCriteria, page: LibraryBrowseResponse) =
        LibraryUiState(criteria = criteria, result = page, items = page.items.content).keepingPage()

    private fun ids(items: List<LibraryItemResponse>?) = items?.map { it.novel.id }

    @Test
    fun aTabOpenedAgainStartsFromWhatItLastShowedWhileItLoads() {
        val elsewhere = showing(fantasy, page(1, 2)).loadingCriteria(shelf, same = false)
        val back = elsewhere.loadingCriteria(fantasy, same = false)

        assertEquals(emptyList<Long>(), ids(elsewhere.items))
        assertEquals(listOf(1L, 2L), ids(elsewhere.keptItems(fantasy.tabKey)))
        assertEquals(listOf(1L, 2L), ids(back.items))
        assertEquals(true, back.loading && back.result != null)
    }

    @Test
    fun anotherFilterOnTheOpenTabForgetsEveryKeptTab() {
        val kept = showing(fantasy, page(1)).loadingCriteria(shelf, same = false)
        val filtered = kept.loadingCriteria(shelf.copy(unread = true), same = false)

        assertEquals(setOf(fantasy.tabKey), kept.tabPages.keys)
        assertEquals(emptyMap<String, LibraryTabPage>(), filtered.tabPages)
        assertNull(filtered.loadingCriteria(fantasy.copy(unread = true), same = false).result)
    }

    @Test
    fun aNeighbourIsKeptOnlyUnderTheFiltersStillOpen() {
        val searching = showing(shelf.copy(query = "Dune"), page(1))
        val stale = searching.keepingNeighbour(fantasy, page(2))
        val current = searching.keepingNeighbour(fantasy.copy(query = "Dune"), page(3))

        assertNull(stale.keptItems(fantasy.tabKey))
        assertEquals(listOf(3L), ids(current.keptItems(fantasy.tabKey)))
        assertEquals(setOf(shelf.tabKey), current.keepingOnlyOpenTab().tabPages.keys)
    }

    @Test
    fun keptNovelsFollowTheDownloadedFilter() {
        val kept = showing(fantasy, page(1, 2)).loadingCriteria(shelf, same = false)
        val downloads = LibraryDownloadUiState(counts = mapOf(2L to 4), filter = DownloadedFilter.INCLUDE)

        assertEquals(listOf(2L), ids(kept.copy(downloads = downloads).keptItems(fantasy.tabKey)))
    }
}
