package com.novelrealm.mobile.data.remote.dto.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

private const val CHAPTER_ID = 11L
private const val NOVEL_ID = 2L
private const val CHAPTER_NUMBER = 7

class ChapterDtosTest {

    @Test
    fun chapterWithATitleShowsIt() {
        assertEquals("L'éveil", ChapterDto(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = "L'éveil").displayTitle)
    }

    @Test
    fun chapterWithoutTitleShowsItsNumber() {
        assertEquals("Chapitre 7", ChapterDto(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = null).displayTitle)
        assertEquals("Chapitre 7", ChapterDetailDto(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = " ").displayTitle)
    }
}
