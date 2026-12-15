package com.novelrealm.mobile.feature.novel.order

import com.novelrealm.client.model.ChapterSort
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.detail.reordered
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.filter.ReadFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

private const val NOVEL_ID = 1L

private val Early = chapterResponse(id = 10L, novelId = NOVEL_ID, chapterNumber = 1)
    .copy(createdAt = "2026-01-01T10:00:30.5Z")
private val Late = chapterResponse(id = 20L, novelId = NOVEL_ID, chapterNumber = 2)
    .copy(createdAt = "2026-01-01T10:00:30Z")
private val Offset = chapterResponse(id = 30L, novelId = NOVEL_ID, chapterNumber = 3)
    .copy(createdAt = "2026-01-01T11:00:00+02:00")

/** The order of the chapter list, and when the page keeps the list it ordered before. */
class ChapterOrderTest {

    @Test
    fun theDateSortComparesInstantsWhateverTheirFractionOrOffset() {
        val key = ChapterOrderKey(listOf(Early, Late, Offset), ChapterListFilter(sortBy = ChapterSort.ADDED_AT), true)

        assertEquals(listOf(Offset, Late, Early), key.ordered())
        assertEquals(listOf(Early, Late, Offset), key.copy(ascending = false).ordered())
    }

    @Test
    fun oneInstantWrittenInDifferentFormsGivesOneDateKey() {
        val keys = listOf("2026-01-01T10:00:30.5Z", "2026-01-01T10:00:30.500Z", "2026-01-01T12:00:30.5+02:00")
            .map(::addedAtKey)

        assertEquals(listOf("2026-01-01T10:00:30500000000"), keys.distinct())
    }

    @Test
    fun aBookmarkKeepsTheOrderedListOfAnUnfilteredPage() {
        val page = NovelDetailUiState(NOVEL_ID, chapters = listOf(Early, Late, Offset), ascending = true,
            filter = ChapterListFilter(sortBy = ChapterSort.ADDED_AT)).reordered()

        val bookmarked = page.copy(favoriteChapterIds = setOf(Late.id)).reordered()

        assertSame(page.orderedChapters, bookmarked.orderedChapters)
    }

    @Test
    fun readingAChapterOrdersAgainAPageFilteredOnItsUnreadChapters() {
        val page = NovelDetailUiState(NOVEL_ID, chapters = listOf(Early, Late, Offset), ascending = true,
            filter = ChapterListFilter(read = ReadFilter.UNREAD)).reordered()

        val read = page.copy(progress = mapOf(Late.id to ChapterProgress(chapterId = Late.id, read = true)))
            .reordered()

        assertNotSame(page.orderedChapters, read.orderedChapters)
        assertEquals(listOf(Early, Offset), read.orderedChapters)
    }
}
