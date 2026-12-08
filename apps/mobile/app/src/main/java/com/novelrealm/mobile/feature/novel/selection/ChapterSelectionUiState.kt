// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.core.designsystem.gesture.selectedRange
import com.novelrealm.client.model.ChapterResponse

sealed interface ChapterSelectionChange {

    data class Toggle(val chapterId: Long) : ChapterSelectionChange

    data class ExtendTo(val chapterId: Long) : ChapterSelectionChange

    data object SelectAll : ChapterSelectionChange

    data object Invert : ChapterSelectionChange

    data object Clear : ChapterSelectionChange
}

data class ChapterSelectionUiState(
    val selectedIds: Set<Long> = emptySet(),
) {
    val isActive: Boolean get() = selectedIds.isNotEmpty()

    val count: Int get() = selectedIds.size

    fun after(change: ChapterSelectionChange, chapters: List<ChapterResponse>): ChapterSelectionUiState =
        when (change) {
            is ChapterSelectionChange.Toggle -> select(change.chapterId, chapters, extend = false)
            is ChapterSelectionChange.ExtendTo -> select(change.chapterId, chapters, extend = true)
            ChapterSelectionChange.SelectAll -> copy(selectedIds = chapters.map { it.id }.toSet())
            ChapterSelectionChange.Invert -> copy(selectedIds = chapters.map { it.id }.toSet() - selectedIds)
            ChapterSelectionChange.Clear -> ChapterSelectionUiState()
        }

    fun furthestIn(chapters: List<ChapterResponse>): ChapterResponse? =
        chapters.filter { it.id in selectedIds }.maxByOrNull { it.chapterNumber }

    fun keepingOnly(chapterIds: Set<Long>): ChapterSelectionUiState =
        copy(selectedIds = selectedIds intersect chapterIds)

    private fun select(chapterId: Long, chapters: List<ChapterResponse>, extend: Boolean): ChapterSelectionUiState =
        copy(selectedIds = selectedRange(chapters.map { it.id }, selectedIds, chapterId, extend).toSet())
}

data class SelectionSummary(
    val count: Int,
    val anyUnread: Boolean,
    val anyRead: Boolean,
    val allBookmarked: Boolean,
    val anyBookmarked: Boolean = allBookmarked,
    /** Some chapter of the selection is not on the device. */
    val anyToDownload: Boolean = false,
    /** Some chapter of the selection is on the device. */
    val anyDownloaded: Boolean = false,
)
