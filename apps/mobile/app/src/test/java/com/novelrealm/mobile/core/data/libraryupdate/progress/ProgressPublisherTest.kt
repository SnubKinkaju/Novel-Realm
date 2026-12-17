package com.novelrealm.mobile.core.data.libraryupdate.progress

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressPublisherTest {
    @Test
    fun aSlowRequestReplacesThePreviousTitleEvenWithoutAnotherEvent() = runTest {
        val sent = mutableListOf<ProgressSnapshot>()
        val publisher = ProgressPublisher(this, { testScheduler.currentTime }, sent::add)
        val first = ProgressSnapshot(listOf("Missing"), 0, 3)
        val active = ProgressSnapshot(listOf("Waiting"), 2, 3)

        publisher.offer(first)
        publisher.offer(ProgressSnapshot(listOf("Other"), 1, 3))
        advanceTimeBy(300)
        publisher.offer(active)
        advanceTimeBy(199)
        assertEquals(listOf(first), sent)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(first, active), sent)
    }

    @Test
    fun cancellingDiscardsThePendingChangeAndTheNextRunStartsImmediately() = runTest {
        val sent = mutableListOf<ProgressSnapshot>()
        val publisher = ProgressPublisher(this, { testScheduler.currentTime }, sent::add)
        val first = ProgressSnapshot(listOf("First"), 0, 2)
        val fresh = ProgressSnapshot(listOf("Fresh"), 0, 1)
        val finished = ProgressSnapshot(emptyList(), 1, 1)

        publisher.offer(first)
        publisher.offer(ProgressSnapshot(listOf("Old"), 1, 2))
        publisher.clear()
        publisher.publish()
        publisher.offer(fresh)
        publisher.offer(finished)
        assertEquals(listOf(first, fresh, finished), sent)

        advanceUntilIdle()
        assertEquals(listOf(first, fresh, finished), sent)
    }

    @Test
    fun sourcesFinishingOutOfOrderReportTheRemainingTitlesAndCountTogether() {
        val sent = mutableListOf<ProgressSnapshot>()
        val tracker = ProgressTracker(3) { titles, done, total -> sent.add(ProgressSnapshot(titles, done, total)) }

        tracker.start(1L, "A")
        tracker.start(2L, "B")
        tracker.start(3L, "A")
        tracker.finish(3L)

        assertEquals(ProgressSnapshot(listOf("A", "B"), 1, 3), sent.last())

        tracker.finish(1L)
        tracker.finish(2L)
        assertEquals(ProgressSnapshot(emptyList(), 3, 3), sent.last())
    }
}
