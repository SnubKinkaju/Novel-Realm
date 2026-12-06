package com.novelrealm.mobile.core.designsystem.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class NrMotionTest {
    @Test
    fun animationScaleSelectsTheMotionPolicy() {
        assertEquals(NrMotion.Instant, NrMotion.fromScale(0f))
        assertEquals(NrMotion.Reduced, NrMotion.fromScale(0.5f))
        assertEquals(NrMotion.Full, NrMotion.fromScale(1f))
        assertEquals(NrMotion.Full, NrMotion.fromScale(2f))
    }
}
