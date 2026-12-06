package com.novelrealm.mobile.core.designsystem.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrSwipeGestureTest {
    @Test
    fun aCompactRowCommitsAtThirtyPercentAndAWideRowAtTheAbsoluteLimit() {
        assertEquals(60f, swipeThreshold(200f, 72f), 0.001f)
        assertEquals(72f, swipeThreshold(412f, 72f), 0.001f)
        assertEquals(NrSwipeSide.Start, armedSide(72f, 72f))
        assertEquals(NrSwipeSide.End, armedSide(-72f, 72f))
    }

    @Test
    fun retreatingBeforeReleaseDisarmsBothSides() {
        assertNull(armedSide(71.9f, 72f))
        assertNull(armedSide(-71.9f, 72f))
        assertNull(armedSide(0f, 0f))
    }

    @Test
    fun theBackdropChangesOnlyWithTheSideAndTheThreshold() {
        assertNull(swipeFace(0f, 72f))
        assertEquals(SwipeFace(NrSwipeSide.Start, armed = false), swipeFace(10f, 72f))
        assertEquals(swipeFace(10f, 72f), swipeFace(71.9f, 72f))
        assertEquals(SwipeFace(NrSwipeSide.Start, armed = true), swipeFace(72f, 72f))
        assertEquals(SwipeFace(NrSwipeSide.End, armed = true), swipeFace(-90f, 72f))
    }
}
