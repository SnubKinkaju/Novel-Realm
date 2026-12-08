package com.novelrealm.mobile.core.designsystem.scroll

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbPositionTest {
    private class Metrics(
        override var scrollOffset: Int = 0,
        override var contentSize: Int = 5_000,
        override val viewportSize: Int = 1_000,
    ) : ScrollIndicatorMetrics

    private class Track(override val indicator: Metrics) : ThumbPosition() {
        override val afterContentPadding = 0
        override val isScrollInProgress = true
        var requestedOffset: Int? = null
            private set

        override suspend fun scrollToOffset(offset: Int) {
            requestedOffset = offset
        }

        fun measure(height: Int = 1_000) = update(height, ThumbTrackPadding(0f, 0f), 100f, isThumbDragged = false)
    }

    private val metrics = Metrics()
    private val track = Track(metrics)

    @Test
    fun theThumbFollowsTheScrolledShareOfTheList() {
        assertTrue(track.measure())
        assertEquals(0f, track.thumbOffsetY, 0f)

        metrics.scrollOffset = 2_000
        track.measure()
        assertEquals(450f, track.thumbOffsetY, 0f)

        metrics.scrollOffset = 4_750
        track.measure()
        assertEquals(900f, track.thumbOffsetY, 0f)
    }

    @Test
    fun draggingTheThumbRequestsTheCorrespondingContentOffset() = runTest {
        track.measure()
        track.scrollTo(track.proportionAt(250f))
        assertEquals(1_111, track.requestedOffset)

        track.scrollTo(track.proportionAt(2_000f))
        assertEquals(4_000, track.requestedOffset)
    }

    @Test
    fun anUnmeasuredOrShortListDoesNotShowAThumb() {
        metrics.contentSize = Int.MAX_VALUE
        assertFalse(track.measure())

        metrics.contentSize = metrics.viewportSize
        assertFalse(track.measure())
    }

    @Test
    fun aTrackShorterThanItsThumbDoesNotScrollTheList() = runTest {
        track.measure(height = 50)
        track.scrollTo(track.proportionAt(50f))

        assertEquals(0f, track.trackHeight, 0f)
        assertEquals(0, track.requestedOffset)
    }
}
