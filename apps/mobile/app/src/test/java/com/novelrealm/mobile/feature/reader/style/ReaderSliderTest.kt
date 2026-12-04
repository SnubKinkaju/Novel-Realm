package com.novelrealm.mobile.feature.reader.style

import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOLERANCE = 0.0001f

class ReaderSliderTest {

    @Test
    fun theFontSizeAndTheMarginAreRoundedToWholeValues() {
        val prefs = ReaderSlider.MARGIN.write(ReaderSlider.FONT_SIZE.write(ReaderPreferences.DEFAULT, 18.6f), 7.4f)

        assertEquals(19, prefs.fontSize)
        assertEquals(7, prefs.margin)
    }

    @Test
    fun theMultipliersAreRoundedToATenth() {
        val lineHeight = ReaderSlider.LINE_HEIGHT.write(ReaderPreferences.DEFAULT, 1.74f)
        val prefs = ReaderSlider.PARAGRAPH_GAP.write(lineHeight, 0.96f)

        assertEquals(1.7f, prefs.lineHeight, TOLERANCE)
        assertEquals(1.0f, prefs.paragraphGap, TOLERANCE)
    }

    @Test
    fun eachSliderReadsTheValueItWrites() {
        ReaderSlider.entries.forEach { slider ->
            val value = slider.range.endInclusive

            assertEquals(slider.name, value, slider.read(slider.write(ReaderPreferences.DEFAULT, value)), TOLERANCE)
        }
    }

    @Test
    fun aSliderOnlyChangesItsOwnPreference() {
        val prefs = ReaderSlider.MARGIN.write(ReaderPreferences.DEFAULT, 0f)

        assertEquals(ReaderPreferences.DEFAULT.copy(margin = 0), prefs)
    }
}
