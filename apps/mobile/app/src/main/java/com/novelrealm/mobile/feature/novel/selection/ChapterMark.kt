package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.feature.novel.detail.MarkScope
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.detail.idsChangingBookmark
import com.novelrealm.mobile.feature.novel.detail.idsChangingRead
import com.novelrealm.mobile.feature.novel.detail.restoredProgress
import com.novelrealm.mobile.feature.novel.detail.withBookmarks
import com.novelrealm.mobile.feature.novel.detail.withReadState

internal fun NovelDetailUiState.markFor(action: NovelDetailAction): ChapterMark? = when (action) {
    is NovelDetailAction.MarkChapterRead -> ChapterMark(listOf(action.chapterId), action.read, false, MarkScope.ROW)
    is NovelDetailAction.MarkSelectedRead ->
        ChapterMark(selection.selectedIds.toList(), action.read, false, MarkScope.BULK)
    NovelDetailAction.MarkPreviousAsRead -> selection.furthestIn(chapters)?.let { selected ->
        ChapterMark(chapters.filter { it.chapterNumber < selected.chapterNumber }.map { it.id },
            true, false, MarkScope.BULK)
    }
    is NovelDetailAction.ToggleBookmark -> ChapterMark(
        ids = listOf(action.chapterId), enabled = action.chapterId !in favoriteChapterIds,
        bookmark = true, scope = MarkScope.ROW,
    )
    is NovelDetailAction.BookmarkSelected -> ChapterMark(
        selection.selectedIds.toList(), action.bookmarked, true, MarkScope.BULK,
    )
    else -> null
}

internal data class ChapterMark(
    val ids: List<Long>,
    val enabled: Boolean,
    val bookmark: Boolean,
    val scope: MarkScope,
) {
    fun changing(before: NovelDetailUiState): ChapterMark = if (bookmark) {
        copy(ids = before.idsChangingBookmark(ids, enabled))
    } else {
        copy(ids = before.idsChangingRead(ids, enabled))
    }

    fun applyTo(state: NovelDetailUiState): NovelDetailUiState {
        val changed = if (bookmark) state.withBookmarks(ids, enabled) else state.withReadState(ids, enabled)

        return scope.applied(changed)
    }

    fun restore(state: NovelDetailUiState, before: NovelDetailUiState): NovelDetailUiState {
        val restored = if (bookmark) {
            val touched = ids.toSet()
            val previous = before.favoriteChapterIds.intersect(touched)
            state.copy(favoriteChapterIds = state.favoriteChapterIds - touched + previous)
        } else {
            state.restoredProgress(ids, before)
        }

        val numbers = before.numbersOf(ids)

        val message = if (bookmark) bookmarkFailure(numbers) else readFailure(numbers, enabled)

        return scope.refused(restored, before).copy(listError = message)
    }
}
