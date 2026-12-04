package com.novelrealm.mobile.ui.history

import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import org.junit.Assert.assertEquals
import org.junit.Test

private const val CHAPTER_NUMBER = 12
private const val HALF_READ = 42
private const val FULLY_SCROLLED = 100

class HistoryListTest {

    @Test
    fun aChapterLeftHalfwayShowsHowFarItWasRead() {
        assertEquals("Chapitre 12 • 42 %", historyDetails(entry(read = false, scrollPosition = HALF_READ)))
    }

    @Test
    fun aReadChapterShowsNoPercent() {
        assertEquals("Chapitre 12", historyDetails(entry(read = true, scrollPosition = HALF_READ)))
    }

    @Test
    fun aChapterNotStartedOrScrolledToTheEndShowsNoPercent() {
        assertEquals("Chapitre 12", historyDetails(entry(read = false, scrollPosition = 0)))
        assertEquals("Chapitre 12", historyDetails(entry(read = false, scrollPosition = FULLY_SCROLLED)))
    }

    private fun entry(read: Boolean, scrollPosition: Int) = HistoryEntryDto(
        chapterId = 1,
        chapterNumber = CHAPTER_NUMBER,
        novelId = 1,
        read = read,
        scrollPosition = scrollPosition,
    )
}
