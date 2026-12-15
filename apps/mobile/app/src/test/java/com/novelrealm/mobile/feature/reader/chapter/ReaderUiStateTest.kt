package com.novelrealm.mobile.feature.reader.chapter

import com.novelrealm.mobile.core.data.reading.ChapterProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CHAPTER_ID = 5L
private const val SAVED_PERCENT = 42

class ReaderUiStateTest {

    @Test
    fun theFirstPositionOfAChapterIsAlwaysSaved() {
        assertTrue(shouldSavePosition(percent = 1, lastSavedPercent = NO_SAVED_PERCENT))
    }

    @Test
    fun aPositionIsSavedAgainOnlyAfterAMoveOfThreePoints() {
        assertFalse(shouldSavePosition(percent = 22, lastSavedPercent = 20))
        assertTrue(shouldSavePosition(percent = 23, lastSavedPercent = 20))
        assertTrue(shouldSavePosition(percent = 17, lastSavedPercent = 20))
    }

    @Test
    fun theEndOfTheChapterIsSavedEvenAfterASmallMove() {
        assertTrue(shouldSavePosition(percent = FINISHED_PERCENT + 1, lastSavedPercent = FINISHED_PERCENT))
        assertFalse(shouldSavePosition(percent = FINISHED_PERCENT, lastSavedPercent = FINISHED_PERCENT))
    }

    @Test
    fun theResumePositionIsTheSavedOneUntilTheChapterIsRead() {
        val saved = ChapterProgress(chapterId = CHAPTER_ID, scrollPosition = SAVED_PERCENT)

        assertEquals(0, resumePercent(null))
        assertEquals(SAVED_PERCENT, resumePercent(saved))
        assertEquals(0, resumePercent(saved.copy(read = true)))
    }

    @Test
    fun aHeadingMayBreakAfterTheHyphensOfACompoundWordButNowhereElse() {
        val heading = breakableHeading("Chapter 277: Two-Hundred-and-Seventy-Seven - Self-made")

        assertEquals("Chapter 277: Two-\u200BHundred-\u200Band-\u200BSeventy-\u200BSeven - Self-\u200Bmade", heading)
        assertEquals("Chapitre 3 - 12-14", breakableHeading("Chapitre 3 - 12-14"))
    }
}
