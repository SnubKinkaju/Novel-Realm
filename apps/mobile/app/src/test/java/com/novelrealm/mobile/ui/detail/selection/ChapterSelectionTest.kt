package com.novelrealm.mobile.ui.detail.selection

import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL_ID = 1L

/** Chapters 1 to 6, with ids 10 to 60, in their natural order. */
private val Chapters = (1..6).map { number ->
    ChapterDto(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

class ChapterSelectionTest {

    @Test
    fun toggleChecksThenUnchecksAChapterAndAnchorsOnIt() {
        val checked = ChapterSelection().after(ChapterSelectionChange.Toggle(20L), Chapters)
        val unchecked = checked.after(ChapterSelectionChange.Toggle(20L), Chapters)

        assertEquals(ChapterSelection(selectedIds = setOf(20L), anchorId = 20L), checked)
        assertEquals(ChapterSelection(selectedIds = emptySet(), anchorId = 20L), unchecked)
        assertFalse(unchecked.isActive)
    }

    @Test
    fun extendingFromTheAnchorTakesTheRangeInNaturalOrder() {
        val anchored = ChapterSelection().after(ChapterSelectionChange.Toggle(50L), Chapters)

        val extended = anchored.after(ChapterSelectionChange.ExtendTo(20L), Chapters)

        assertEquals(setOf(20L, 30L, 40L, 50L), extended.selectedIds)
        assertEquals(20L, extended.anchorId)
    }

    @Test
    fun extendingWithoutASelectionChecksTheChapterAlone() {
        val extended = ChapterSelection(anchorId = 10L).after(ChapterSelectionChange.ExtendTo(40L), Chapters)

        assertEquals(ChapterSelection(selectedIds = setOf(40L), anchorId = 40L), extended)
    }

    @Test
    fun invertChecksWhatWasNotAndKeepsTheAnchor() {
        val selection = ChapterSelection(selectedIds = setOf(10L, 30L), anchorId = 30L)

        val inverted = selection.after(ChapterSelectionChange.Invert, Chapters)

        assertEquals(ChapterSelection(selectedIds = setOf(20L, 40L, 50L, 60L), anchorId = 30L), inverted)
    }

    @Test
    fun selectAllThenClearEndsSelectionMode() {
        val all = ChapterSelection().after(ChapterSelectionChange.SelectAll, Chapters)
        val cleared = all.after(ChapterSelectionChange.Clear, Chapters)

        assertEquals(Chapters.size, all.count)
        assertEquals(ChapterSelection(), cleared)
    }

    @Test
    fun furthestIsTheSelectedChapterWithTheHighestNumber() {
        val selection = ChapterSelection(selectedIds = setOf(50L, 20L))

        assertEquals(Chapters[4], selection.furthestIn(Chapters.asReversed()))
        assertNull(ChapterSelection().furthestIn(Chapters))
    }
}
