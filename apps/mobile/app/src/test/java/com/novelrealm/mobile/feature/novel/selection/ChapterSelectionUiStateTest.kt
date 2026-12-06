package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL_ID = 1L

/** Chapters 1 to 6, with ids 10 to 60, in their natural order. */
private val Chapters = (1..6).map { number ->
    chapterResponse(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

class ChapterSelectionUiStateTest {

    @Test
    fun toggleChecksThenUnchecksAChapter() {
        val checked = ChapterSelectionUiState().after(ChapterSelectionChange.Toggle(20L), Chapters)
        val unchecked = checked.after(ChapterSelectionChange.Toggle(20L), Chapters)

        assertEquals(ChapterSelectionUiState(selectedIds = setOf(20L)), checked)
        assertEquals(ChapterSelectionUiState(selectedIds = emptySet()), unchecked)
        assertFalse(unchecked.isActive)
    }

    @Test
    fun extendingFromOneChapterTakesTheRangeInNaturalOrder() {
        val anchored = ChapterSelectionUiState().after(ChapterSelectionChange.Toggle(50L), Chapters)

        val extended = anchored.after(ChapterSelectionChange.ExtendTo(20L), Chapters)

        assertEquals(setOf(20L, 30L, 40L, 50L), extended.selectedIds)
    }

    @Test
    fun longPressUsesTheOuterBoundariesInEitherDisplayOrder() {
        listOf(Chapters, Chapters.reversed()).forEach { order ->
            val ids = order.map { it.id }
            val selection = ChapterSelectionUiState(setOf(ids[1], ids[4]))
            val above = selection.after(ChapterSelectionChange.ExtendTo(ids[0]), order)
            val below = above.after(ChapterSelectionChange.ExtendTo(ids[5]), order)
            val hole = below.after(ChapterSelectionChange.ExtendTo(ids[3]), order)

            assertEquals(setOf(ids[0], ids[1], ids[4]), above.selectedIds)
            assertEquals(setOf(ids[0], ids[1], ids[4], ids[5]), below.selectedIds)
            assertEquals(ids.toSet() - ids[2], hole.selectedIds)
        }
    }

    @Test
    fun droppingAnEndpointAndFilteringRecomputeTheNextRange() {
        val all = ChapterSelectionUiState().after(ChapterSelectionChange.SelectAll, Chapters)
        val empty = all.after(ChapterSelectionChange.Invert, Chapters)
        val outer = empty.after(ChapterSelectionChange.Toggle(10L), Chapters)
            .after(ChapterSelectionChange.Toggle(50L), Chapters)
        val remaining = outer.after(ChapterSelectionChange.ExtendTo(10L), Chapters)
        val visible = Chapters.filter { it.id != 30L }
        val extended = remaining.keepingOnly(visible.map { it.id }.toSet())
            .after(ChapterSelectionChange.ExtendTo(20L), visible)

        assertEquals(extended, extended.after(ChapterSelectionChange.Toggle(30L), visible))
        assertEquals(extended, extended.after(ChapterSelectionChange.ExtendTo(30L), visible))
        assertEquals(setOf(50L), remaining.selectedIds)
        assertEquals(setOf(20L, 40L, 50L), extended.selectedIds)
    }

    @Test
    fun extendingWithoutASelectionChecksTheChapterAlone() {
        val extended = ChapterSelectionUiState().after(ChapterSelectionChange.ExtendTo(40L), Chapters)

        assertEquals(ChapterSelectionUiState(selectedIds = setOf(40L)), extended)
    }

    @Test
    fun invertChecksWhatWasNot() {
        val selection = ChapterSelectionUiState(selectedIds = setOf(10L, 30L))

        val inverted = selection.after(ChapterSelectionChange.Invert, Chapters)

        assertEquals(ChapterSelectionUiState(selectedIds = setOf(20L, 40L, 50L, 60L)), inverted)
    }

    @Test
    fun selectAllThenClearEndsSelectionMode() {
        val all = ChapterSelectionUiState().after(ChapterSelectionChange.SelectAll, Chapters)
        val cleared = all.after(ChapterSelectionChange.Clear, Chapters)

        assertEquals(Chapters.size, all.count)
        assertEquals(ChapterSelectionUiState(), cleared)
    }

    @Test
    fun furthestIsTheSelectedChapterWithTheHighestNumber() {
        val selection = ChapterSelectionUiState(selectedIds = setOf(50L, 20L))

        assertEquals(Chapters[4], selection.furthestIn(Chapters.asReversed()))
        assertNull(ChapterSelectionUiState().furthestIn(Chapters))
    }

    @Test
    fun keepingOnlyTheChaptersShownUnselectsTheOthersAndEndsAnEmptySelection() {
        val selection = ChapterSelectionUiState(selectedIds = setOf(10L, 20L))

        assertEquals(setOf(20L), selection.keepingOnly(setOf(20L, 30L)).selectedIds)
        assertFalse(selection.keepingOnly(setOf(30L)).isActive)
    }
}
