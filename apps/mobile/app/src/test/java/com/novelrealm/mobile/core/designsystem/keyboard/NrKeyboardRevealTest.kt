package com.novelrealm.mobile.core.designsystem.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class NrKeyboardRevealTest {
    @Test
    fun aClosedKeyboardHidesTheRow() {
        assertEquals(0f, keyboardOpening(current = 0, source = 0, target = 0), 0f)
    }

    @Test
    fun anOpeningKeyboardRevealsTheRowInProportion() {
        assertEquals(0.25f, keyboardOpening(current = 200, source = 0, target = 800), 0f)
    }

    @Test
    fun aClosingKeyboardHidesTheRowInProportion() {
        assertEquals(0.75f, keyboardOpening(current = 600, source = 800, target = 0), 0f)
    }

    @Test
    fun aKeyboardAtRestShowsTheWholeRow() {
        assertEquals(1f, keyboardOpening(current = 800, source = 800, target = 800), 0f)
    }
}
