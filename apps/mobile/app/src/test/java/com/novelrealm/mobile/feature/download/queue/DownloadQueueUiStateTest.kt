package com.novelrealm.mobile.feature.download.queue

import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.core.data.download.DownloadWait
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadQueueUiStateTest {

    private val items = listOf(
        ChapterDownload(1L, "Roman", 10L, 2, "", publishedAt = "2026-12-02T10:00:00Z"),
        ChapterDownload(1L, "Roman", 11L, 1, "", publishedAt = "2026-12-03T10:00:00Z"),
        ChapterDownload(2L, "Autre", 12L, 3, "", publishedAt = "2026-12-01T10:00:00Z"),
    )

    @Test
    fun sortsTheQueueByPublicationOrByChapterNumberAsMihonsMenu() {
        assertEquals(listOf(11L, 10L, 12L), items.sortedFor(QueueSort.NEWEST))
        assertEquals(listOf(12L, 10L, 11L), items.sortedFor(QueueSort.OLDEST))
        assertEquals(listOf(11L, 10L, 12L), items.sortedFor(QueueSort.NUMBER_ASCENDING))
        assertEquals(listOf(12L, 10L, 11L), items.sortedFor(QueueSort.NUMBER_DESCENDING))
    }

    @Test
    fun aQueueWaitingForItsNetworkOffersToResumeRatherThanToPause() {
        val queue = DownloadQueue(items)

        assertTrue(DownloadQueueUiState(queue, running = true).canPause)
        assertFalse(DownloadQueueUiState(queue, running = false, waiting = DownloadWait.NO_WIFI).canPause)
        assertFalse(DownloadQueueUiState(queue.copy(paused = true), running = false).canPause)
    }
}
