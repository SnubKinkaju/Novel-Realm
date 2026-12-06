package com.novelrealm.mobile.core.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadQueueTest {

    private fun download(id: Long, novelId: Long = 1L) = ChapterDownload(novelId, "Roman", id, id.toInt(), "")

    private fun queueOf(vararg ids: Long) = DownloadQueue().enqueue(ids.map { download(it) })

    @Test
    fun aChapterAlreadyQueuedIsNotQueuedTwice() {
        val queue = queueOf(1L, 2L).enqueue(listOf(download(2L), download(3L)))

        assertEquals(listOf(1L, 2L, 3L), queue.items.map { it.chapterId })
    }

    @Test
    fun atMostThreeChaptersDownloadAtOnceInTheOrderOfTheQueue() {
        var queue = queueOf(1L, 2L, 3L, 4L, 5L)

        queue.nextToStart().forEach { queue = queue.started(it.chapterId) }

        assertEquals(listOf(1L, 2L, 3L), queue.running.map { it.chapterId })
        assertEquals(emptyList<ChapterDownload>(), queue.nextToStart())
    }

    @Test
    fun aChapterFailingThreeTimesStaysInErrorUntilTheQueueResumes() {
        var queue = queueOf(1L)

        repeat(MAX_ATTEMPTS) { queue = queue.started(1L).failed(1L, counted = true) }

        assertEquals(DownloadPhase.ERROR, queue.statusOf(1L)?.state)
        assertFalse(queue.hasWork)
        assertEquals(DownloadPhase.QUEUED, queue.resume().statusOf(1L)?.state)
    }

    @Test
    fun aLostNetworkDoesNotCountAsAnAttempt() {
        val queue = queueOf(1L).started(1L).failed(1L, counted = false)

        assertEquals(0, queue.items.single().attempts)
        assertEquals(DownloadPhase.QUEUED, queue.statusOf(1L)?.state)
    }

    @Test
    fun pausingSendsTheRunningChaptersBackToWaitingAndStartsNothing() {
        val queue = queueOf(1L, 2L).started(1L).progressed(1L, 40).pause()

        assertEquals(ChapterDownloadStatus(DownloadPhase.QUEUED, 0), queue.statusOf(1L))
        assertEquals(emptyList<ChapterDownload>(), queue.nextToStart())
        assertTrue(queue.resume().hasWork)
    }

    @Test
    fun aCompletedChapterLeavesTheQueue() {
        val queue = queueOf(1L, 2L).started(1L).completed(1L)

        assertEquals(listOf(2L), queue.items.map { it.chapterId })
    }

    @Test
    fun itemsMoveToTheTopOrTheBottom() {
        val queue = queueOf(1L, 2L, 3L)

        assertEquals(listOf(3L, 1L, 2L), queue.moveToTop(3L).items.map { it.chapterId })
        assertEquals(listOf(2L, 3L, 1L), queue.moveToBottom(1L).items.map { it.chapterId })
    }

    @Test
    fun aRestoredQueueHasNothingDownloading() {
        val queue = queueOf(1L).started(1L).progressed(1L, 60).restored()

        assertEquals(ChapterDownloadStatus(DownloadPhase.QUEUED, 0), queue.statusOf(1L))
    }

    @Test
    fun aDragOrASortPutsItsOrderFirstAndKeepsTheRestAfter() {
        val queue = queueOf(1L, 2L, 3L, 4L).reordered(listOf(3L, 1L, 9L))

        assertEquals(listOf(3L, 1L, 2L, 4L), queue.items.map { it.chapterId })
    }

    @Test
    fun aSeriesMovesWholeToTheTopOrTheBottomInItsOrder() {
        val queue = DownloadQueue().enqueue(listOf(download(1L, 1L), download(2L, 2L), download(3L, 1L),
            download(4L, 2L)))

        assertEquals(listOf(2L, 4L, 1L, 3L), queue.moveSeries(2L, toTop = true).items.map { it.chapterId })
        assertEquals(listOf(2L, 4L, 1L, 3L), queue.moveSeries(1L, toTop = false).items.map { it.chapterId })
    }

    @Test
    fun cancellingASeriesKeepsTheOtherNovels() {
        val queue = DownloadQueue().enqueue(listOf(download(1L, 1L), download(2L, 2L), download(3L, 1L)))

        assertEquals(listOf(2L), queue.cancelSeries(1L).items.map { it.chapterId })
    }

    @Test
    fun theBatchOfANovelEndsOnceNoneOfItsChaptersWaitsOrDownloads() {
        val queue = DownloadQueue().enqueue(listOf(download(1L, 1L), download(2L, 1L), download(3L, 2L)))
        val failed = queue.completed(1L)
            .started(2L)
            .let { start -> (1..MAX_ATTEMPTS).fold(start) { next, _ -> next.failed(2L, counted = true) } }

        assertTrue(queue.completed(1L).started(2L).hasActive(1L))
        assertFalse(failed.hasActive(1L))
        assertTrue(failed.hasActive(2L))
    }
}
