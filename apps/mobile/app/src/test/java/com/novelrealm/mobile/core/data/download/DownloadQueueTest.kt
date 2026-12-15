package com.novelrealm.mobile.core.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOW = 1_000_000L
private const val PAUSE_MILLIS = 60_000L

class DownloadQueueTest {

    private fun download(id: Long, novelId: Long = 1L, source: String = "") =
        ChapterDownload(novelId, "Roman", id, id.toInt(), "", source = source)

    private fun queueOf(vararg ids: Long) = DownloadQueue().enqueue(ids.map { download(it) })

    @Test
    fun aChapterAlreadyQueuedIsNotQueuedTwice() {
        val queue = queueOf(1L, 2L).enqueue(listOf(download(2L), download(3L)))

        assertEquals(listOf(1L, 2L, 3L), queue.items.map { it.chapterId })
    }

    @Test
    fun aSiteDownloadsOneChapterAtATimeAndAtMostThreeSitesDownloadAtOnce() {
        var queue = DownloadQueue().enqueue(listOf(download(1L, source = "a"), download(2L, source = "a"),
            download(3L, source = "b"), download(4L, source = "c"), download(5L, source = "d")))

        queue.nextToStart(NOW).forEach { queue = queue.started(it.chapterId) }

        assertEquals(listOf(1L, 3L, 4L), queue.running.map { it.chapterId })
        assertEquals(emptyList<ChapterDownload>(), queue.nextToStart(NOW))
    }

    @Test
    fun theNextChapterOfASiteStartsOnceItsChapterLeftTheQueue() {
        val queue = DownloadQueue().enqueue(listOf(download(1L, source = "a"), download(2L, source = "a")))
            .started(1L)

        assertEquals(emptyList<ChapterDownload>(), queue.nextToStart(NOW))
        assertEquals(listOf(2L), queue.completed(1L).nextToStart(NOW).map { it.chapterId })
    }

    @Test
    fun aSiteThatAskedForAPauseStartsNothingUntilItIsOverWhileTheOtherSitesDownload() {
        val queue = DownloadQueue().enqueue(listOf(download(1L, source = "a"), download(2L, source = "a"),
            download(3L, source = "b"))).started(1L).failed(1L, counted = true).waits(1L, NOW + PAUSE_MILLIS)

        assertEquals(listOf(3L), queue.nextToStart(NOW).map { it.chapterId })
        assertEquals(NOW + PAUSE_MILLIS, queue.waitsUntil(NOW))
        assertEquals(listOf(1L, 3L), queue.nextToStart(NOW + PAUSE_MILLIS).map { it.chapterId })
        assertNull(queue.waitsUntil(NOW + PAUSE_MILLIS))
    }

    @Test
    fun aChapterThatStartsAgainNoLongerHoldsItsSiteAndOneInErrorHoldsNothing() {
        val held = queueOf(1L).started(1L).failed(1L, counted = true).waits(1L, NOW + PAUSE_MILLIS)
        val inError = queueOf(1L).started(1L).failed(1L, counted = true, final = true).waits(1L, NOW + PAUSE_MILLIS)

        assertEquals(0L, held.started(1L).items.single().waitsUntil)
        assertNull(inError.waitsUntil(NOW))
        assertEquals(DownloadPhase.ERROR, inError.statusOf(1L)?.state)
    }

    @Test
    fun aFailureNoAttemptCanHelpPutsTheChapterInErrorAtOnce() {
        val queue = queueOf(1L, 2L).started(1L).failed(1L, counted = true, final = true)

        assertEquals(DownloadPhase.ERROR, queue.statusOf(1L)?.state)
        assertEquals(listOf(2L), queue.nextToStart(NOW).map { it.chapterId })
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
    fun theChapterKeepsWhyItFailedAndTheQueueTellsWhichJustGaveUp() {
        val before = queueOf(1L, 2L).started(1L).failed(1L, counted = true, final = true, reason = "SITE_DOWN")
        val after = before.started(2L).failed(2L, counted = true, final = true)

        assertEquals("SITE_DOWN", before.items.first().failure)
        assertEquals(listOf(2L), after.failedSince(before).map { it.chapterId })
        assertEquals(emptyList<ChapterDownload>(), after.failedSince(after))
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
        assertEquals(emptyList<ChapterDownload>(), queue.nextToStart(NOW))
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
