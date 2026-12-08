package com.novelrealm.mobile.core.ui.activity

import com.novelrealm.client.model.PostBookResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityArticleTest {
    @Test
    fun aChapterShowsItsNumberAndTitle() {
        val line = bookCardLine(book(chapterNumber = 12, chapterTitle = "L'éveil"))

        assertEquals("Chapitre 12 · L'éveil", line)
    }

    @Test
    fun aVeiledChapterWithoutTitleShowsItsNumberAlone() {
        val line = bookCardLine(book(chapterNumber = 40, chapterTitle = null))

        assertEquals("Chapitre 40", line)
    }

    @Test
    fun theWholeNovelShowsItsAuthor() {
        assertEquals("Guiltythree", bookCardLine(book(author = "Guiltythree")))
    }

    @Test
    fun theWholeNovelWithoutAuthorShowsRoman() {
        assertEquals("Roman", bookCardLine(book()))
    }

    private fun book(chapterNumber: Int? = null, chapterTitle: String? = null, author: String? = null) =
        PostBookResponse(novelId = 1, title = "Shadow Slave", coverImageUrl = null, chapterId = chapterNumber?.toLong(),
            chapterNumber = chapterNumber, chapterTitle = chapterTitle, author = author)
}
