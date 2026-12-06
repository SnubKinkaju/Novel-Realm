package com.novelrealm.mobile.core.ui.startup

import org.junit.Assert.assertEquals
import org.junit.Test

class FirstDrawGateTest {
    @Test
    fun aHeldGateLetsTheFirstDrawThroughOnceOpenedOrOnceItsCapPassed() {
        val gate = FirstDrawGate(held = true, capMillis = 500)
        val before = listOf(gate.lets(499), gate.lets(500))
        gate.open()

        assertEquals(listOf(false, true), before)
        assertEquals(true, gate.lets(0))
        assertEquals(true, FirstDrawGate(held = false).lets(0))
    }
}
