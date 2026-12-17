package com.novelrealm.mobile.core.designsystem.focusmenu

import org.junit.Assert.assertEquals
import org.junit.Test

class NrFocusMenuTest {
    @Test
    fun theActionsScrollInTheSpaceLeftByTheCopyAndReactions() {
        assertEquals(188, focusMenuHeight(safeHeight = 460, copy = 184, accessory = 64, gap = 8))
        assertEquals(252, focusMenuHeight(safeHeight = 460, copy = 184, accessory = 0, gap = 8))
        assertEquals(0, focusMenuHeight(safeHeight = 100, copy = 40, accessory = 64, gap = 8))
    }

    @Test
    fun theGroupMovesOnlyEnoughToKeepBothEndsBetweenTheSystemBars() {
        assertEquals(0, fitShift(start = 80, end = 300, min = 30, max = 420))
        assertEquals(12, fitShift(start = 18, end = 300, min = 30, max = 420))
        assertEquals(-44, fitShift(start = 80, end = 464, min = 30, max = 420))
    }
}
