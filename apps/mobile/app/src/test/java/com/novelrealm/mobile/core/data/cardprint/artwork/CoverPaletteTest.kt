package com.novelrealm.mobile.core.data.cardprint.artwork

import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast
import com.novelrealm.mobile.core.data.cardprint.composition.PaletteRecipe
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverPaletteTest {
    private val recipe = PaletteRecipe(64, 4, 60, 3)
    private val ink = 0xff433422.toInt()
    private val ivory = 0xfffff8ea.toInt()
    private val fallback = CoverPalette(ink, ivory)

    @Test
    fun ignoresTransparentPixelsAndRanksEqualBinsByColor() {
        val samples = intArrayOf(
            0x00112233,
            0xffddaa00.toInt(),
            0xff122230.toInt(),
            0xff142434.toInt(),
            0xffddaa00.toInt(),
        )

        assertEquals(
            CoverPalette(0xff132332.toInt(), 0xffddaa00.toInt()),
            coverPalette(samples, recipe, fallback, ivory),
        )
    }

    @Test
    fun derivesASecondToneFromMonochromeAndUsesPaperColorsWithoutSamples() {
        assertEquals(
            CoverPalette(ink, CardContrast.mix(ink, ivory, 0.35f)),
            coverPalette(intArrayOf(ink), recipe, fallback, ivory),
        )

        assertEquals(fallback, coverPalette(intArrayOf(0x00112233), recipe, fallback, ivory))
    }

    @Test
    fun keepsUpToThreeDistinctColoursMostFrequentFirst() {
        val samples = intArrayOf(0xff102030.toInt(), 0xff102030.toInt(), 0xff102030.toInt(), 0xff102030.toInt(),
            0xffe0c020.toInt(), 0xffe0c020.toInt(), 0xffe0c020.toInt(), 0xff20a0e0.toInt(), 0xff20a0e0.toInt(),
            0xffff0000.toInt())

        val palette = coverPalette(samples, recipe, fallback, ivory)

        assertEquals(listOf(0xff102030.toInt(), 0xffe0c020.toInt(), 0xff20a0e0.toInt()), palette.colors)
    }
}
