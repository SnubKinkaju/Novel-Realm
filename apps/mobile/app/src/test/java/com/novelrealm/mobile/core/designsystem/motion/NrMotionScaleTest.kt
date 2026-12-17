package com.novelrealm.mobile.feature.reader.quote.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionLevelTest {

    @Test
    fun removedAnimationsShowEveryStateAtOnce() {
        val level = MotionLevel.forAnimatorScale(0f)

        assertEquals(MotionLevel.NONE, level)
        assertFalse(level.animated)
        assertFalse(level.decorated)
    }

    @Test
    fun aShortenedScaleKeepsTheFadesAndDropsTheDecoration() {
        val level = MotionLevel.forAnimatorScale(0.5f)

        assertEquals(MotionLevel.REDUCED, level)
        assertTrue(level.animated)
        assertFalse(level.decorated)
    }

    @Test
    fun theDefaultOrASlowerScalePlaysEverything() {
        assertEquals(MotionLevel.FULL, MotionLevel.forAnimatorScale(1f))
        assertEquals(MotionLevel.FULL, MotionLevel.forAnimatorScale(5f))
        assertTrue(MotionLevel.FULL.decorated)
    }

    @Test
    fun anUnreadableScaleFallsBackToFullMotion() {
        assertEquals(MotionLevel.FULL, MotionLevel.forAnimatorScale(Float.NaN))
    }
}
