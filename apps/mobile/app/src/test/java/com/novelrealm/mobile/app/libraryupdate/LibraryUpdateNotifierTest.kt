package com.novelrealm.mobile.app.libraryupdate

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.refresh.FoundChapter
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryUpdateNotifierTest {

    private fun chapters(vararg numbers: Int) = numbers.map { FoundChapter(it.toLong(), it, null, "Chapter $it") }

    @Test
    fun oneChapterIsNamedByItsNumberAsTheSiteGivesIt() {
        val halfway = FoundChapter(1, 12, BigDecimal("12.50"), "Interlude")

        assertEquals(UiText.Resource(R.string.notification_library_chapter_single_message, listOf("12.5")),
            chaptersDescription(listOf(halfway)))
    }

    @Test
    fun aFewChaptersAreAllNamedInOrder() {
        assertEquals(UiText.Resource(R.string.notification_library_chapters_multiple_message, listOf("3, 4, 5")),
            chaptersDescription(chapters(5, 3, 4)))
    }

    @Test
    fun beyondFiveChaptersTheOthersAreCounted() {
        assertEquals(UiText.Plural(R.plurals.notification_library_chapters_multiple_and_more_message, 2,
            listOf("1, 2, 3, 4, 5", 2)), chaptersDescription(chapters(1, 2, 3, 4, 5, 6, 7)))
    }

    @Test
    fun chaptersSharingANumberCountAsMore() {
        assertEquals(UiText.Resource(R.string.notification_library_chapter_single_and_more_message, listOf("9", 1)),
            chaptersDescription(chapters(9, 9)))
    }
}
