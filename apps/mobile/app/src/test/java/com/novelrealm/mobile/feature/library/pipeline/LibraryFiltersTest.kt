package com.novelrealm.mobile.feature.library.pipeline

import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFiltersTest {

    private val fresh = libraryItem(1, "Fresh", Counts(total = 10))
    private val started = libraryItem(2, "Started", Counts(total = 10, read = 4, bookmarks = 1))
    private val finished = libraryItem(3, "Finished", Counts(total = 10, read = 10))

    private val library = listOf(fresh, started, finished)

    private fun ids(items: List<LibraryItem>) = items.map { it.id }

    @Test
    fun theUnreadFilterKeepsOrDropsTheNovelsWithUnreadChapters() {
        val unread = ItemPreferences(filters = ItemFilters(unread = TriStateFilter.ENABLED_IS))
        val read = ItemPreferences(filters = ItemFilters(unread = TriStateFilter.ENABLED_NOT))

        assertEquals(listOf(1L, 2L), ids(library.applyFilters(unread)))
        assertEquals(listOf(3L), ids(library.applyFilters(read)))
    }

    @Test
    fun theStartedAndBookmarkedFiltersReadTheCountsOfTheLibrary() {
        val started = ItemPreferences(filters = ItemFilters(started = TriStateFilter.ENABLED_IS))
        val bookmarked = ItemPreferences(filters = ItemFilters(bookmarked = TriStateFilter.ENABLED_IS))

        assertEquals(listOf(2L, 3L), ids(library.applyFilters(started)))
        assertEquals(listOf(2L), ids(library.applyFilters(bookmarked)))
    }

    @Test
    fun theDownloadedOnlyModeKeepsTheDownloadedNovelsWhateverTheFilterSays() {
        val downloadedOnly = ItemPreferences(globalFilterDownloaded = true)
        val downloaded = library.map { if (it.id == 2L) it.copy(downloadCount = 3) else it }

        assertEquals(listOf(2L), ids(downloaded.applyFilters(downloadedOnly)))
        assertEquals(listOf(1L, 2L, 3L), ids(downloaded.applyFilters(ItemPreferences())))
    }

    @Test
    fun theIntervalFilterAppliesOnlyWhileTheSmartUpdateSkipsTheNovelsOutsideTheirPeriod() {
        val custom = started.copy(libraryNovel = started.libraryNovel.copy(
            novel = started.libraryNovel.novel.copy(fetchInterval = -3)))
        val novels = listOf(fresh, custom)
        val filters = ItemFilters(intervalCustom = TriStateFilter.ENABLED_IS)

        assertEquals(listOf(1L, 2L), ids(novels.applyFilters(ItemPreferences(filters = filters))))
        assertEquals(listOf(2L), ids(novels.applyFilters(ItemPreferences(skipOutsideReleasePeriod = true,
            filters = filters))))
    }

    @Test
    fun theSearchReadsMihonsGrammar() {
        assertEquals(listOf(1L, 2L, 3L), ids(library.applySearch(null)))
        assertEquals(listOf(2L), ids(library.applySearch("star")))
        assertEquals(listOf(1L, 3L), ids(library.applySearch("-star")))
        assertEquals(listOf(1L, 3L), ids(library.applySearch("fresh || title:finished")))
        assertEquals(listOf(1L, 2L), ids(library.applySearch("unread>=6")))
        assertEquals(listOf(3L), ids(library.applySearch("read=10 source:site")))
        assertEquals(emptyList<Long>(), ids(library.applySearch("author:someone")))
    }

    @Test
    fun anEmptyFieldAsksForTheNovelsWithoutIt() {
        assertEquals(listOf(1L, 2L, 3L), ids(library.applySearch("author:\"\"")))
        assertEquals(listOf(2L), ids(library.applySearch("id=2")))
    }
}
