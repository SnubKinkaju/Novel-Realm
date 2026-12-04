package com.novelrealm.mobile.ui.detail.novel

import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.ui.detail.chapters.ChapterRowState
import com.novelrealm.mobile.ui.detail.header.NovelActionSummary
import com.novelrealm.mobile.ui.detail.selection.ChapterSelection
import com.novelrealm.mobile.ui.detail.selection.SelectionSummary
import com.novelrealm.mobile.ui.detail.shelves.CategoryPickerState

data class NovelDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val novel: NovelDetailDto? = null,
    val chapters: List<ChapterDto> = emptyList(),
    val progress: Map<Long, ChapterProgressDto> = emptyMap(),
    val favoriteChapterIds: Set<Long> = emptySet(),
    val libraryStatus: String? = null,
    val categories: List<CategoryDto> = emptyList(),
    val commentCounts: Map<Long, Long> = emptyMap(),
    val selection: ChapterSelection = ChapterSelection(),
    val ascending: Boolean = true,
) {
    val inLibrary: Boolean get() = libraryStatus != null

    val orderedChapters: List<ChapterDto>
        get() = if (ascending) chapters else chapters.asReversed()

    val readCount: Int get() = chapters.count { isRead(it.id) }

    val resumeChapter: ChapterDto?
        get() = chapters.firstOrNull { !isRead(it.id) }

    val shelvedCategoryIds: Set<Long>
        get() {
            val novelId = novel?.id ?: return emptySet()
            return categories.filter { it.holds(novelId) }.map { it.id }.toSet()
        }

    val actionSummary: NovelActionSummary
        get() = NovelActionSummary(
            inLibrary = inLibrary,
            shelvesCount = shelvedCategoryIds.size,
            reviewCount = novel?.ratingCount ?: 0L,
        )

    val categoryPicker: CategoryPickerState
        get() = CategoryPickerState(categories = categories, shelvedIds = shelvedCategoryIds, inLibrary = inLibrary)

    val selectionSummary: SelectionSummary
        get() = SelectionSummary(
            count = selection.count,
            total = chapters.size,
            allBookmarked = selection.selectedIds.all { it in favoriteChapterIds },
        )

    fun rowOf(chapter: ChapterDto): ChapterRowState = ChapterRowState(
        chapter = chapter,
        progress = progress[chapter.id],
        bookmarked = chapter.id in favoriteChapterIds,
        commentCount = commentCounts[chapter.id] ?: 0L,
        selected = chapter.id in selection.selectedIds,
    )

    private fun isRead(chapterId: Long): Boolean = progress[chapterId]?.read == true
}

fun CategoryDto.holds(novelId: Long): Boolean = novels.any { it.id == novelId }
