package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.reading.historyEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class HistoryListTest {
    private val chapter = historyEntry(10, 1).copy(chapterNumber = 3, readAt = "2026-01-01T23:30:00Z")
    private val other = historyEntry(20, 2)
    private val entries = listOf(chapter, other)

    @Test
    fun subtitleShowsChapterAndLocalTime() {
        assertEquals("Ch. 3 – 00:30", historySubtitle(chapter, ZoneId.of("Europe/Paris")))
        assertEquals("Ch. 3 – 18:30", historySubtitle(chapter, ZoneId.of("America/New_York")))
    }

    @Test
    fun searchingAMixedCaseTitleKeepsTheOriginalOrder() {
        assertEquals(entries, historyMatches(entries, " rOmAn "))
        assertEquals(listOf(other), historyMatches(entries, other.novelTitle))
    }

    @Test
    fun closingSearchRestoresAllRows() {
        assertEquals(entries, historyMatches(entries, null))
        assertEquals(entries, historyMatches(entries, ""))
    }

    @Test
    fun searchMatchesNovelTitlesOnly() {
        assertEquals(emptyList<Any>(), historyMatches(entries, chapter.chapterTitle))
        assertEquals(emptyList<Any>(), historyMatches(entries, "Absent"))
    }

    @Test
    fun onlyTheNewestVisibleChapterRepresentsEachNovel() {
        val older = chapter.copy(chapterId = 17)
        val journal = HistoryUiState(entries = listOf(chapter, other, older))
        assertEquals(listOf(chapter, other), historyMatches(journal.visibleEntries, null))

        val dismissed = journal.copy(hidden = mapOf(chapter.chapterId to chapter.readAt))
        assertEquals(listOf(other, older), historyMatches(dismissed.visibleEntries, null))
    }

    @Test
    fun dismissalIsSpecificToOneReading() {
        val state = HistoryUiState(entries = entries, hidden = mapOf(chapter.chapterId to chapter.readAt))
        assertEquals(listOf(other), state.visibleEntries)

        val reread = chapter.copy(readAt = "2026-03-01T12:00:00Z")
        assertEquals(listOf(reread), state.copy(entries = listOf(reread)).visibleEntries)
    }
}
