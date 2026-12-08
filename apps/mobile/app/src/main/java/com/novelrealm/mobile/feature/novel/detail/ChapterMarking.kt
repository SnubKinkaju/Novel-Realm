package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionUiState

internal fun NovelDetailUiState.idsChangingRead(chapterIds: List<Long>, read: Boolean): List<Long> =
    chapterIds.filter { isRead(it) != read }

internal fun NovelDetailUiState.idsChangingBookmark(chapterIds: List<Long>, bookmarked: Boolean): List<Long> =
    chapterIds.filter { (it in favoriteChapterIds) != bookmarked }

internal fun NovelDetailUiState.withReadState(chapterIds: List<Long>, read: Boolean): NovelDetailUiState {
    val changed = chapterIds.associateWith { id ->
        (progress[id] ?: ChapterProgress(chapterId = id)).copy(read = read)
    }

    return copy(progress = progress + changed)
}

internal fun NovelDetailUiState.withBookmarks(chapterIds: List<Long>, bookmarked: Boolean): NovelDetailUiState =
    copy(
        favoriteChapterIds = if (bookmarked) {
            favoriteChapterIds + chapterIds
        } else {
            favoriteChapterIds - chapterIds.toSet()
        },
    )

internal fun NovelDetailUiState.restoredProgress(
    chapterIds: List<Long>,
    before: NovelDetailUiState,
): NovelDetailUiState {
    val previous = chapterIds.mapNotNull { id -> before.progress[id]?.let { id to it } }

    return copy(progress = progress - chapterIds.toSet() + previous)
}

internal enum class MarkScope {
    ROW,
    BULK,
    ;

    fun applied(state: NovelDetailUiState): NovelDetailUiState =
        if (this == BULK) state.copy(selection = ChapterSelectionUiState()) else state

    fun refused(state: NovelDetailUiState, before: NovelDetailUiState): NovelDetailUiState =
        if (this == BULK) state.copy(selection = before.selection) else state
}
