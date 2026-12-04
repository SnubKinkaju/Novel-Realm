package com.novelrealm.mobile.ui.reader.chapter.session

import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto

data class ReaderUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val chapter: ChapterDetailDto? = null,
    val chapters: List<ChapterDto> = emptyList(),
    /** The resume position to restore, as a percentage; 0 once the chapter is read. */
    val initialPercent: Int = 0,
    val isFavorite: Boolean = false,
    val isRead: Boolean = false,
    val previousChapter: ChapterDto? = null,
    val nextChapter: ChapterDto? = null,
) {
    val hasPrevious: Boolean get() = previousChapter != null

    val hasNext: Boolean get() = nextChapter != null

    /** The rank of the current chapter in the novel, from 1; 0 when unknown. */
    val position: Int get() = chapters.indexOfFirst { it.id == chapter?.id } + 1
}
