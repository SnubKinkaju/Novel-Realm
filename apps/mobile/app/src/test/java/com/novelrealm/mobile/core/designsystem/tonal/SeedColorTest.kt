package com.novelrealm.mobile.core.designsystem.tonal

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SeedColorTest {
    @Test
    fun aGreyPictureHasNoSeed() {
        val greys = IntArray(400) { 0xFF000000.toInt() or (it % 256 * 0x010101) }

        assertNull(seedOf(greys))
    }

    @Test
    fun theColourfulHueLeadsOverTheGreyAndTheTransparentPixels() {
        val blue = 0xFF1E40AF.toInt()
        val pixels = IntArray(100) { 0xFF808080.toInt() } + IntArray(30) { blue } + IntArray(80) { 0x00FF0000 }
        val seed = requireNotNull(seedOf(pixels))

        assertTrue(abs(labOf(seed).hue - labOf(blue).hue) < 1)
    }

    @Test
    fun theLargerVividAreaWinsOverASmallerOne() {
        val teal = 0xFF0D9488.toInt()
        val pixels = IntArray(80) { teal } + IntArray(20) { 0xFFF59E0B.toInt() }
        val seed = requireNotNull(seedOf(pixels))

        assertTrue(abs(labOf(seed).hue - labOf(teal).hue) < 1)
    }
}
