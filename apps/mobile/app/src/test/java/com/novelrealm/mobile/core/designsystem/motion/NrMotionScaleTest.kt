package com.novelrealm.mobile.core.designsystem.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NrMotionScaleTest {

    @Test
    fun removedAnimationsShowEveryStateAtOnce() {
        val level = NrMotion.fromScale(0f)

        assertEquals(NrMotion.Instant, level)
        assertFalse(level.animated)
        assertFalse(level.decorated)
    }

    @Test
    fun aShortenedScaleKeepsTheFadesAndDropsTheDecoration() {
        val level = NrMotion.fromScale(0.5f)

        assertEquals(NrMotion.Reduced, level)
        assertTrue(level.animated)
        assertFalse(level.decorated)
    }

    @Test
    fun theDefaultOrASlowerScalePlaysEverything() {
        assertEquals(NrMotion.Full, NrMotion.fromScale(1f))
        assertEquals(NrMotion.Full, NrMotion.fromScale(5f))
        assertTrue(NrMotion.Full.decorated)
    }

    @Test
    fun anUnreadableScaleFallsBackToFullMotion() {
        assertEquals(NrMotion.Full, NrMotion.fromScale(Float.NaN))
    }
}
