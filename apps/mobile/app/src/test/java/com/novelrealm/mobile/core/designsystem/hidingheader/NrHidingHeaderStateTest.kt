package com.novelrealm.mobile.core.designsystem.hidingheader

import org.junit.Assert.assertEquals
import org.junit.Test

class NrHidingHeaderStateTest {
    @Test
    fun theHeaderFollowsTheFingerWithinItsHeightAndStaysShownAtTheTop() {
        val header = NrHidingHeaderState(100f)
        var top = false

        header.pinned = { top }
        header.follow(-40f)

        val partly = header.offset
        header.follow(-200f)

        val hidden = header.offset
        header.follow(30f)

        val back = header.offset
        top = true
        header.follow(-50f)

        assertEquals(listOf(-40f, -100f, -70f, 0f), listOf(partly, hidden, back, header.offset))
    }

    @Test
    fun aFlingDownHidesItAndASlowReleaseSnapsToTheNearestEnd() {
        val header = NrHidingHeaderState(100f)

        header.follow(-30f)

        val near = header.restingOffset(0f)
        val flungDown = header.restingOffset(-1_000f)
        header.follow(-40f)

        val far = header.restingOffset(0f)
        val flungUp = header.restingOffset(1_000f)

        assertEquals(listOf(0f, -100f, -100f, 0f), listOf(near, flungDown, far, flungUp))
    }

    @Test
    fun withReducedMotionItJumpsWithTheDirectionOfTheScroll() {
        val header = NrHidingHeaderState(100f, follows = false)

        header.follow(-5f)

        val hidden = header.offset
        header.follow(3f)

        assertEquals(listOf(-100f, 0f), listOf(hidden, header.offset))
    }
}
