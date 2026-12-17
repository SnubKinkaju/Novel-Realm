package com.novelrealm.mobile.core.ui.selection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterSelectionTest {
    private val saved = SelectedChapter(1L, true, false, started = true, downloaded = true, failed = false)
    private val failed = SelectedChapter(2L, false, false, started = false, downloaded = false, failed = true)

    @Test
    fun aMixedSelectionAddsOnlyMissingBookmarksAndRetriesOnlyMissingFiles() {
        val selection = ChapterSelection(listOf(saved, failed))

        assertEquals(listOf(2L), selection.unbookmarked)
        assertEquals(listOf(1L), selection.downloaded)
        assertEquals(listOf(2L), selection.missing)
        assertTrue(selection.retry)
    }

    @Test
    fun theProgressOfAStartedChapterCanBeClearedBeforeItIsReadThrough() {
        val started = ChapterSelection(listOf(saved))
        val unopened = ChapterSelection(listOf(failed))

        assertTrue(started.canMarkRead)
        assertTrue(started.canMarkUnread)
        assertFalse(unopened.canMarkUnread)
    }

    @Test
    fun aFinishedChapterCanOnlyBeMarkedUnread() {
        val selection = ChapterSelection(listOf(saved.copy(read = true)))

        assertFalse(selection.canMarkRead)
        assertTrue(selection.canMarkUnread)
    }
}
