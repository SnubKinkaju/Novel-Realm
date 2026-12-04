package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import org.junit.Assert.assertEquals
import org.junit.Test

private const val CHAPTER_ID = 11L
private const val NOVEL_ID = 2L
private const val CHAPTER_NUMBER = 7

class ChapterTitleFormatterTest {

    @Test
    fun chapterWithATitleShowsIt() {
        assertEquals("L'éveil", chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = "L'éveil").displayTitle)
    }

    @Test
    fun chapterWithoutTitleShowsItsNumber() {
        val untitled = chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = "")
        val blank = chapterDetailResponse(chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = " "))

        assertEquals("Chapitre 7", untitled.displayTitle)
        assertEquals("Chapitre 7", blank.displayTitle)
    }
}
