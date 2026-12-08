package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.download.DownloadedFilter
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryUiStateTest {
    private val items = (1L..5L).map { LibraryItemResponse("date", emptyList(),
        "v$it", followedNovel(it), 0, ReadingStatus.READING, 3) }
    private val state = LibraryUiState(items = items)

    @Test
    fun aTapAddsANovelToTheSelectionAndASecondTapTakesItBack() {
        val one = state.select(2)
        assertEquals(setOf(2L), one.selection)
        assertEquals(emptySet<Long>(), one.select(2).selection)
    }

    @Test
    fun aLongPressSelectsTheRangeFromTheLastNovelTouchedInBothDirections() {
        val forward = state.select(2).select(5, range = true)
        val reverse = forward.select(3, range = true)

        assertEquals(setOf(2L, 3L, 4L, 5L), forward.selection)
        assertEquals(3L, reverse.rangeAnchor?.novelId)
        assertEquals((1L..5L).toSet(), reverse.select(1, range = true).selection)
    }

    @Test
    fun extendingAfterDeselectingOrSwitchingCategorySelectsOnlyTheTarget() {
        val one = state.select(1).select(2).select(2)
        val shelf = state.criteria.copy(scope = ShelfScopeType.CATEGORY, categoryId = 3)
        val other = state.copy(criteria = shelf).select(1).copy(criteria = shelf.copy(categoryId = 7))

        assertEquals(setOf(1L, 4L), one.select(4, range = true).selection)
        assertEquals(setOf(1L, 4L), other.select(4, range = true).selection)
    }

    @Test
    fun selectAllAndInvertWorkOnTheLoadedNovels() {
        val some = state.select(1).select(3)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), some.allSelected())
        assertEquals(setOf(2L, 4L, 5L), some.selectCategory(invert = true).select(4, range = true).selection)
        assertNull(some.selectCategory(invert = false).rangeAnchor)
        assertEquals(listOf(1L, 3L), some.selectedItems.map { it.novel.id })
    }

    @Test
    fun withTheDownloadedFilterSelectionsCoverOnlyTheShownNovels() {
        val downloads = LibraryDownloadUiState(counts = mapOf(1L to 2, 3L to 1), filter = DownloadedFilter.INCLUDE)
        val everything = state.select(1).select(2).select(3).select(4).select(5)
        val filtered = everything.withDownloads(downloads)

        assertEquals(setOf(1L, 3L), filtered.selection)
        assertNull(state.select(4).withDownloads(downloads).rangeAnchor)
        assertEquals(setOf(1L, 3L), filtered.allSelected())
        assertEquals(setOf(3L), filtered.select(3).inverted())
        assertEquals(setOf(1L, 3L), state.withDownloads(downloads).select(1).select(3, range = true).selection)
        assertEquals(listOf(1L, 3L), filtered.selectedItems.map { it.novel.id })
    }

    @Test
    fun selectionSpansTheWholeCategoryAcrossRequestBoundaries() {
        val novels = (1L..105L).map { items.first().copy(novel = followedNovel(it)) }
        val all = state.copy(items = novels).allSelected()

        assertEquals(105, all.size)
        assertEquals((101L..105L).toSet(), state.copy(items = novels, selection = all.take(100).toSet()).inverted())
    }
}
