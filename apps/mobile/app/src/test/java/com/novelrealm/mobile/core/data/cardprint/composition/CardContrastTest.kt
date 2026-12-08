package com.novelrealm.mobile.core.data.cardprint.composition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardContrastTest {
    @Test
    fun onlyAConflictingBackgroundRequiresProtection() {
        val ink = 0xFFFFF8EA.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(0, CardContrast.veil(ink, black, black, 4.5))

        val white = -1
        val veil = CardContrast.veil(ink, white, black, 4.5)
        val protected = CardContrast.mix(white, black, veil / 255f)
        assertTrue(veil in 1 until 255)
        assertTrue(CardContrast.ratio(CardContrast.luminance(ink), CardContrast.luminance(protected)) >= 4.5)
    }
}
