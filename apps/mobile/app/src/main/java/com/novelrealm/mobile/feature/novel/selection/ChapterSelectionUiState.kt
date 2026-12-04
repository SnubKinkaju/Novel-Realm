package com.novelrealm.mobile.ui.detail.selection

import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto

sealed interface ChapterSelectionChange {

    data class Toggle(val chapterId: Long) : ChapterSelectionChange

    /** Selects every chapter between the last one toggled and this one, both included. */
    data class ExtendTo(val chapterId: Long) : ChapterSelectionChange

    data object SelectAll : ChapterSelectionChange

    data object Invert : ChapterSelectionChange

    data object Clear : ChapterSelectionChange
}

/**
 * The chapters checked in selection mode, which is off while none is. [anchorId] is the last chapter toggled by hand,
 * where a range starts.
 */
data class ChapterSelection(
    val selectedIds: Set<Long> = emptySet(),
    val anchorId: Long? = null,
) {
    val isActive: Boolean get() = selectedIds.isNotEmpty()

    val count: Int get() = selectedIds.size

    /** [chapters] are in their natural order. */
    fun after(change: ChapterSelectionChange, chapters: List<ChapterDto>): ChapterSelection = when (change) {
        is ChapterSelectionChange.Toggle -> toggled(change.chapterId)
        is ChapterSelectionChange.ExtendTo -> extendedTo(change.chapterId, chapters)
        ChapterSelectionChange.SelectAll -> copy(selectedIds = chapters.map { it.id }.toSet())
        ChapterSelectionChange.Invert -> copy(selectedIds = chapters.map { it.id }.toSet() - selectedIds)
        ChapterSelectionChange.Clear -> ChapterSelection()
    }

    fun furthestIn(chapters: List<ChapterDto>): ChapterDto? =
        chapters.filter { it.id in selectedIds }.maxByOrNull { it.chapterNumber }

    private fun toggled(chapterId: Long): ChapterSelection {
        val ids = if (chapterId in selectedIds) selectedIds - chapterId else selectedIds + chapterId

        return ChapterSelection(selectedIds = ids, anchorId = chapterId)
    }

    /**
     * The range is taken in the natural order of the chapters, not the order shown: reversing the sort changes the
     * direction a range is walked, not what it holds. Without an anchor, the chapter is toggled alone.
     */
    private fun extendedTo(chapterId: Long, chapters: List<ChapterDto>): ChapterSelection {
        val from = chapters.indexOfFirst { it.id == anchorId }
        val to = chapters.indexOfFirst { it.id == chapterId }

        if (!isActive || from < 0 || to < 0) return toggled(chapterId)

        val range = chapters.subList(minOf(from, to), maxOf(from, to) + 1).map { it.id }

        return ChapterSelection(selectedIds = selectedIds + range, anchorId = chapterId)
    }
}
