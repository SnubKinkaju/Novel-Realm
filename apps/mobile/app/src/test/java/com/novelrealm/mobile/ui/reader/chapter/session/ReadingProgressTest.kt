package com.novelrealm.mobile.ui.reader.chapter.session

import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CHAPTER_ID = 5L
private const val SAVED_PERCENT = 42

class ReadingProgressTest {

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
        val saved = ChapterProgressDto(chapterId = CHAPTER_ID, scrollPosition = SAVED_PERCENT)

        assertEquals(0, resumePercent(null))
        assertEquals(SAVED_PERCENT, resumePercent(saved))
        assertEquals(0, resumePercent(saved.copy(read = true)))
    }
}
