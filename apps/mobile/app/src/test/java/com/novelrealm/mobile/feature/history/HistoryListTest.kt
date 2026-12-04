package com.novelrealm.mobile.feature.history

import com.novelrealm.mobile.core.data.reading.READ_AT
import com.novelrealm.mobile.core.data.reading.historyEntry
import com.novelrealm.mobile.core.ui.date.timeLabel
import org.junit.Assert.assertEquals
import org.junit.Test

private const val CHAPTER_NUMBER = 12
private const val HALF_READ = 42
private const val FULLY_SCROLLED = 100
private val READ_TIME = timeLabel(READ_AT)

class HistoryListTest {

    @Test
    fun aChapterLeftHalfwayShowsHowFarItWasRead() {
        assertEquals("Chapitre 12 • $READ_TIME • 42 %", historyDetails(entry(read = false, scrollPosition = HALF_READ)))
    }

    @Test
    fun aReadChapterShowsNoPercent() {
        assertEquals("Chapitre 12 • $READ_TIME", historyDetails(entry(read = true, scrollPosition = HALF_READ)))
    }

    @Test
    fun aChapterNotStartedOrScrolledToTheEndShowsNoPercent() {
        assertEquals("Chapitre 12 • $READ_TIME", historyDetails(entry(read = false, scrollPosition = 0)))
        assertEquals("Chapitre 12 • $READ_TIME", historyDetails(entry(read = false, scrollPosition = FULLY_SCROLLED)))
    }

    private fun entry(read: Boolean, scrollPosition: Int) =
        historyEntry(chapterId = 1, novelId = 1, read = read, scrollPosition = scrollPosition)
            .copy(chapterNumber = CHAPTER_NUMBER)
}
