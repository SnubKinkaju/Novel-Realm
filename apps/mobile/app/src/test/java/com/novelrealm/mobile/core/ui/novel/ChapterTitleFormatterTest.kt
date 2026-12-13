package com.novelrealm.mobile.core.ui.novel

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CHAPTER_ID = 11L
private const val NOVEL_ID = 2L
private const val CHAPTER_NUMBER = 7

class ChapterTitleFormatterTest {

    @Test
    fun chapterWithATitleShowsIt() {
        assertEquals(UiText.Raw("L'éveil"),
            chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = "L'éveil").displayTitle)
    }

    @Test
    fun chapterWithoutTitleShowsItsNumber() {
        val untitled = chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = "")
        val blank = chapterDetailResponse(chapterResponse(CHAPTER_ID, NOVEL_ID, CHAPTER_NUMBER, title = " "))

        assertEquals(UiText.Resource(R.string.common_chapter_number, listOf(7)), untitled.displayTitle)
        assertEquals(UiText.Resource(R.string.common_chapter_number, listOf(7)), blank.displayTitle)
    }

    @Test
    fun aTitleNamesItsNumberInFrenchOrEnglish() {
        assertTrue(titleNamesNumber("Chapitre 12", 12))
        assertTrue(titleNamesNumber("Chapitre 1 — La marée 1", 1))
        assertTrue(titleNamesNumber("Chapter 1 - 1: Nightmare Begins", 1))
        assertTrue(titleNamesNumber("Chapter 355 : The Ball (4)", 355))
        assertTrue(titleNamesNumber("Chapter 94 94 – Favor", 94))
        assertTrue(titleNamesNumber("Ch. 12", 12))
        assertTrue(titleNamesNumber("12. L'éveil", 12))
        assertTrue(titleNamesNumber("Chapitre 007", 7))
    }

    @Test
    fun aTitleThatNamesAnotherNumberOrNoneDoesNot() {
        assertFalse(titleNamesNumber("Chapter 67: Bizarre (2)", 68))
        assertFalse(titleNamesNumber("Chapter 120", 12))
        assertFalse(titleNamesNumber("Chapter 12.5", 12))
        assertFalse(titleNamesNumber("Chapter 12.5", 1))
        assertFalse(titleNamesNumber("Chapter chapter 124", 124))
        assertFalse(titleNamesNumber("L'éveil du 12", 12))
        assertFalse(titleNamesNumber("Review chapter", 1))
    }

    @Test
    fun theChapterLineShowsTheNumberOnce() {
        assertEquals(UiText.Resource(R.string.common_chapter_number, listOf(7)), chapterLine(" ", CHAPTER_NUMBER))
        assertEquals(
            UiText.Resource(R.string.ui_chapter_title_label,
                listOf(UiText.Resource(R.string.common_chapter_number, listOf(7)), "L'éveil")),
                    chapterLine("L'éveil", CHAPTER_NUMBER))
        assertEquals(UiText.Raw("Chapter 7 - 7: Slave Caravan"),
            chapterLine("Chapter 7 - 7: Slave Caravan", CHAPTER_NUMBER))
        assertEquals(
            UiText.Resource(R.string.ui_chapter_title_label,
                listOf(UiText.Resource(R.string.common_chapter_number, listOf(7)), "Chapter 6: Journey (1)")),
                    chapterLine("Chapter 6: Journey (1)", CHAPTER_NUMBER))
    }
}
