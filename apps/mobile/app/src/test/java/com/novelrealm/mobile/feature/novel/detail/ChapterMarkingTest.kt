package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.filter.ReadFilter
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionUiState
import com.novelrealm.mobile.feature.novel.selection.markFor
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOVEL_ID = 1L

private val Chapters = (1..20).map { number ->
    chapterResponse(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

private val Page = NovelDetailUiState(novelId = NOVEL_ID, isLoading = false, chapters = Chapters, ascending = true)

class ChapterMarkingTest {

    @Test
    fun markingPreviousChaptersLeavesTheSelectedChapterUntouched() {
        val page = Page.copy(selection = ChapterSelectionUiState(setOf(30L)), ascending = false)
        val mark = requireNotNull(page.markFor(NovelDetailAction.MarkPreviousAsRead))
        assertEquals(listOf(10L, 20L), mark.ids)
    }

    @Test
    fun markingPreviousFromTheFirstChapterHasNoTargets() {
        val reversed = Page.copy(ascending = false, selection = ChapterSelectionUiState(setOf(10L)))

        assertEquals(emptyList<Long>(), reversed.markFor(NovelDetailAction.MarkPreviousAsRead)?.ids)
    }

    @Test
    fun onlyTheChaptersWhoseStateChangesAreKept() {
        val page = Page.copy(progress = mapOf(20L to ChapterProgress(chapterId = 20L, read = true)))

        assertEquals(listOf(10L, 30L), page.idsChangingRead(listOf(10L, 20L, 30L), read = true))
        assertEquals(listOf(20L), page.idsChangingRead(listOf(10L, 20L, 30L), read = false))
    }

    @Test
    fun markingPreviousIncludesHiddenChaptersImmediately() {
        val page = Page.copy(filter = ChapterListFilter(query = "4"), selection = ChapterSelectionUiState(setOf(40L)))
        val mark = requireNotNull(page.markFor(NovelDetailAction.MarkPreviousAsRead)).changing(page)

        assertEquals(listOf(10L, 20L, 30L), mark.ids)
        assertEquals(mark.ids.toSet(), mark.applyTo(page).progress.keys)
    }

    @Test
    fun markingTheVisibleSelectionUnreadKeepsPositionsAcrossFilters() {
        val read = Chapters.associate { it.id to ChapterProgress(chapterId = it.id, read = true, scrollPosition = 42) }
        val page = Page.copy(progress = read, filter = ChapterListFilter(query = "2"))
        val visible = page.shownChapters.map { it.id }
        val selected = page.copy(selection = ChapterSelectionUiState(visible.toSet()))
        val mark = requireNotNull(selected.markFor(NovelDetailAction.MarkSelectedRead(false))).changing(selected)
        val changed = mark.applyTo(page)

        assertEquals(visible, mark.ids)
        assertEquals(visible.toSet(), changed.progress.filterValues { !it.read }.keys)
        assertEquals(setOf(42), changed.progress.values.map { it.scrollPosition }.toSet())
    }

    @Test
    fun bulkBookmarkChangesOnlyTheMissingBookmarks() {
        val selection = ChapterSelectionUiState(Chapters.mapTo(mutableSetOf()) { it.id })
        val bookmarks = Chapters.take(4).mapTo(mutableSetOf()) { it.id }
        val page = Page.copy(selection = selection, favoriteChapterIds = bookmarks)
        val mark = requireNotNull(page.markFor(NovelDetailAction.BookmarkSelected(true))).changing(page)
        val changed = mark.applyTo(page)

        assertEquals(Chapters.drop(4).map { it.id }, mark.ids)
        assertEquals(selection.selectedIds, changed.favoriteChapterIds)
        assertEquals(emptySet<Long>(), changed.selection.selectedIds)
    }

    @Test
    fun reversingOneReadMarkKeepsTheBookmarkAndOtherReadMarks() {
        val marked = Page.withReadState(listOf(10L, 20L), true).withBookmarks(listOf(10L), true)
        val change = requireNotNull(marked.markFor(NovelDetailAction.MarkChapterRead(20L, false)))
        val result = change.changing(marked).applyTo(marked)

        assertEquals(setOf(10L), result.progress.filterValues { it.read }.keys)
        assertEquals(setOf(10L), result.favoriteChapterIds)
    }

    @Test
    fun restoringARefusedWriteKeepsTheSavedPosition() {
        val before = Page.copy(progress = mapOf(20L to ChapterProgress(chapterId = 20L, scrollPosition = 42)))
        val shown = before.withReadState(listOf(10L, 20L), read = true)
        val restored = shown.restoredProgress(listOf(10L, 20L), before)

        assertEquals(before.progress, restored.progress)
    }

    @Test
    fun aStartedFilterKeepsTheChaptersBegunAndNotRead() {
        val page = Page.copy(
            filter = ChapterListFilter(read = ReadFilter.STARTED),
            progress = mapOf(
                10L to ChapterProgress(chapterId = 10L, read = true, scrollPosition = 50),
                20L to ChapterProgress(chapterId = 20L, scrollPosition = 50),
            ),
        )

        assertEquals(listOf(20L), page.shownChapters.map { it.id })
    }
}
