package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterMarkWordingTest {

    @Test
    fun theUpToLabelSaysTheChapterIsIncluded() {
        assertEquals(UiText.Resource(R.string.novel_mark_read_up_to_label, listOf(12)), markReadUpToLabel(12))
    }

    @Test
    fun aBookmarkFailureIdentifiesTheChapterToRetry() {
        assertEquals(UiText.Plural(R.plurals.novel_bookmark_failed_message, 1, listOf(7)),
            bookmarkFailure(listOf(7)))
    }

    @Test
    fun aFailureNamesTheChapterWhenItIsAlone() {
        assertEquals(UiText.Plural(R.plurals.novel_mark_unread_failed_message, 1, listOf(7)),
            readFailure(listOf(7), read = false))
        assertEquals(UiText.Plural(R.plurals.novel_mark_read_failed_message, 2),
            readFailure(listOf(7, 8), read = true))
    }

    @Test
    fun aFailedBookmarkSelectionNamesTheNumberOfChapters() {
        assertEquals(UiText.Plural(R.plurals.novel_bookmark_failed_message, 3),
            bookmarkFailure(listOf(5, 7, 9)))
    }
}
