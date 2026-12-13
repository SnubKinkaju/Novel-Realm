package com.novelrealm.mobile.feature.novel.filter

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun row(number: Int, title: String = "", progress: ChapterProgress? = null, bookmarked: Boolean = false) =
    ChapterRowUiState(
        chapter = chapterResponse(id = number * 10L, novelId = 1L, chapterNumber = number, title = title),
        progress = progress,
        bookmarked = bookmarked,
        selected = false,
    )

class ChapterListFilterTest {

    @Test
    fun theDefaultFilterIsInactiveAndKeepsEveryChapter() {
        val filter = ChapterListFilter()

        assertFalse(filter.isActive)
        assertTrue(filter.matches(row(1)))
    }

    @Test
    fun aBlankSearchDoesNotCountAsAFilter() {
        assertFalse(ChapterListFilter(query = "  ").isActive)
    }

    @Test
    fun theSearchIgnoresCaseAndReadsTheFallbackTitle() {
        val filter = ChapterListFilter(query = "CHAPITRE 12")

        assertTrue(filter.matches(row(12), "Chapitre %s"))
        assertTrue(filter.copy(query = "Chapter 12").matches(row(12), "Chapter %s"))
        assertFalse(filter.matches(row(12, title = "Le désert"), "Chapitre %s"))
    }

    @Test
    fun aChapterBegunIsUnreadAndStartedButNotRead() {
        val begun = row(2, progress = ChapterProgress(chapterId = 20L, scrollPosition = 42))

        assertTrue(ChapterListFilter(read = ReadFilter.UNREAD).matches(begun))
        assertTrue(ChapterListFilter(read = ReadFilter.STARTED).matches(begun))
        assertFalse(ChapterListFilter(read = ReadFilter.READ).matches(begun))
    }

    @Test
    fun theBookmarksCombineWithTheReadState() {
        val filter = ChapterListFilter(read = ReadFilter.UNREAD, bookmarkedOnly = true)

        assertTrue(filter.matches(row(3, bookmarked = true)))
        assertFalse(filter.matches(row(3)))
        assertFalse(filter.matches(row(3, progress = ChapterProgress(chapterId = 30L, read = true), bookmarked = true)))
    }
}
