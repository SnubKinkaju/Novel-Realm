package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionUiState
import com.novelrealm.mobile.feature.novel.selection.SelectionSummary

data class NovelDetailUiState(
    val novelId: Long,
    val isLoading: Boolean = true,
    val error: String? = null,
    val novel: NovelDetailResponse? = null,
    val chapters: List<ChapterResponse> = emptyList(),
    val progress: Map<Long, ChapterProgress> = emptyMap(),
    val favoriteChapterIds: Set<Long> = emptySet(),
    val commentCounts: Map<Long, Long> = emptyMap(),
    val selection: ChapterSelectionUiState = ChapterSelectionUiState(),
    val ascending: Boolean = true,
) {
    val orderedChapters: List<ChapterResponse>
        get() = if (ascending) chapters else chapters.asReversed()

    val readCount: Int get() = chapters.count { isRead(it.id) }

    val resumeChapter: ChapterResponse?
        get() = chapters.firstOrNull { !isRead(it.id) }

    val selectionSummary: SelectionSummary
        get() = SelectionSummary(
            count = selection.count,
            total = chapters.size,
            allBookmarked = selection.selectedIds.all { it in favoriteChapterIds },
        )

    fun rowOf(chapter: ChapterResponse): ChapterRowUiState = ChapterRowUiState(
        chapter = chapter,
        progress = progress[chapter.id],
        bookmarked = chapter.id in favoriteChapterIds,
        commentCount = commentCounts[chapter.id] ?: 0L,
        selected = chapter.id in selection.selectedIds,
    )

    private fun isRead(chapterId: Long): Boolean = progress[chapterId]?.read == true
}

internal fun NovelDetailUiState.afterSelection(change: ChapterSelectionChange): NovelDetailUiState =
    copy(selection = selection.after(change, chapters))

/** Every chapter up to this one by chapter number, so that the result does not depend on the sort order. */
internal fun NovelDetailUiState.chapterIdsUpTo(chapterId: Long): List<Long> {
    val target = chapters.firstOrNull { it.id == chapterId } ?: return emptyList()

    return chapters.filter { it.chapterNumber <= target.chapterNumber }.map { it.id }
}

internal fun NovelDetailUiState.chapterIdsUpToSelection(): List<Long> {
    val furthest = selection.furthestIn(chapters) ?: return emptyList()

    return chapterIdsUpTo(furthest.id)
}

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
