package com.novelrealm.mobile.feature.reader.style

import com.novelrealm.mobile.core.preference.reader.ReaderSettings
import java.util.Locale
import kotlin.math.roundToInt

/** Applies a change to the reading preferences, as the preferences store does. */
typealias ReaderSettingsUpdate = ((ReaderSettings) -> ReaderSettings) -> Unit

private const val TENTHS = 10
private const val ONE_DECIMAL = "%.1f"

/** The steps between the ends of each slider: one point of size, a tenth of line height, two dp of margin. */
private const val FONT_SIZE_STEPS = 15
private const val LINE_HEIGHT_STEPS = 10
private const val PARAGRAPH_GAP_STEPS = 9
private const val MARGIN_STEPS = 19

/** A reading preference tuned with a slider, in the reader's sheet as in the settings screen. */
enum class ReaderSlider(val range: ClosedFloatingPointRange<Float>, val steps: Int) {

    FONT_SIZE(ReaderSettings.FONT_SIZE_RANGE, FONT_SIZE_STEPS) {
        override fun read(prefs: ReaderSettings): Float = prefs.fontSize.toFloat()

        override fun write(prefs: ReaderSettings, value: Float): ReaderSettings =
            prefs.copy(fontSize = value.roundToInt())
    },

    LINE_HEIGHT(ReaderSettings.LINE_HEIGHT_RANGE, LINE_HEIGHT_STEPS) {
        override fun read(prefs: ReaderSettings): Float = prefs.lineHeight

        override fun write(prefs: ReaderSettings, value: Float): ReaderSettings =
            prefs.copy(lineHeight = roundToTenth(value))
    },

    PARAGRAPH_GAP(ReaderSettings.PARAGRAPH_GAP_RANGE, PARAGRAPH_GAP_STEPS) {
        override fun read(prefs: ReaderSettings): Float = prefs.paragraphGap

        override fun write(prefs: ReaderSettings, value: Float): ReaderSettings =
            prefs.copy(paragraphGap = roundToTenth(value))
    },

    MARGIN(ReaderSettings.MARGIN_RANGE, MARGIN_STEPS) {
        override fun read(prefs: ReaderSettings): Float = prefs.margin.toFloat()

        override fun write(prefs: ReaderSettings, value: Float): ReaderSettings =
            prefs.copy(margin = value.roundToInt())
    },
    ;

    abstract fun read(prefs: ReaderSettings): Float

    abstract fun write(prefs: ReaderSettings, value: Float): ReaderSettings
}

/** A multiplier shown with one decimal, in the format of the device's locale. */
fun oneDecimal(value: Float, locale: Locale): String = String.format(locale, ONE_DECIMAL, value)

private fun roundToTenth(value: Float): Float = (value * TENTHS).roundToInt() / TENTHS.toFloat()
