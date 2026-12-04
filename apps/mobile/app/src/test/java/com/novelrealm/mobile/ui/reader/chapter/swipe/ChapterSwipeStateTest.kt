package com.novelrealm.mobile.ui.reader.chapter.swipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val THRESHOLD = 100f
private const val MAX_TRAVEL = 150f
private const val TOLERANCE = 0.001f

class ChapterSwipeStateTest {

    private val swipe = ChapterSwipeState(thresholdPx = THRESHOLD, maxTravelPx = MAX_TRAVEL)

    @Test
    fun thePageFollowsTheFingerTowardsAnExistingChapter() {
        swipe.drag(delta = -40f, hasPrevious = false, hasNext = true)

        assertEquals(-40f, swipe.target, TOLERANCE)
        assertTrue(swipe.isDragging)
    }

    @Test
    fun thePageBarelyMovesTowardsAMissingChapter() {
        swipe.drag(delta = 50f, hasPrevious = false, hasNext = true)

        assertEquals(6f, swipe.target, TOLERANCE)
    }

    @Test
    fun thePageNeverTravelsPastItsLimit() {
        swipe.drag(delta = -400f, hasPrevious = true, hasNext = true)

        assertEquals(-MAX_TRAVEL, swipe.target, TOLERANCE)
    }

    @Test
    fun releasingPastTheThresholdOpensThatChapterAndStraightensThePage() {
        swipe.drag(delta = -120f, hasPrevious = true, hasNext = true)

        assertEquals(SwipeDirection.NEXT, swipe.release(hasPrevious = true, hasNext = true))
        assertEquals(0f, swipe.target, TOLERANCE)
        assertFalse(swipe.isDragging)
    }

    @Test
    fun releasingBeforeTheThresholdOpensNothing() {
        swipe.drag(delta = 80f, hasPrevious = true, hasNext = true)

        assertNull(swipe.release(hasPrevious = true, hasNext = true))
        assertEquals(0f, swipe.target, TOLERANCE)
    }

    @Test
    fun releasingTowardsAChapterThatVanishedOpensNothing() {
        swipe.drag(delta = 120f, hasPrevious = true, hasNext = true)

        assertNull(swipe.release(hasPrevious = false, hasNext = true))
    }
}
