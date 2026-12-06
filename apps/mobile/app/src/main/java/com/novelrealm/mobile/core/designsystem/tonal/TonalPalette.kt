package com.novelrealm.mobile.core.designsystem.tonal

private const val SEARCH_STEPS = 18
private const val WHITE_TONE = 100
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

/**
 * The tones of one hue at one chroma, as Material 3 builds a scheme from them: [tone] keeps the tone exact and gives
 * up chroma where the screen cannot show it, so the contrast between two tones never depends on the hue.
 */
class TonalPalette(private val hue: Double, private val chroma: Double) {
    private val tones = HashMap<Int, Int>()

    fun tone(tone: Int): Int = synchronized(tones) { tones.getOrPut(tone) { closest(tone) } }

    private fun closest(tone: Int): Int = when {
        tone <= 0 -> BLACK
        tone >= WHITE_TONE -> WHITE
        else -> argbOf(Lab.polar(tone.toDouble(), shownChroma(tone), hue))
    }

    /** The highest chroma up to the palette's own that the screen can show at [tone], found by halving. */
    private fun shownChroma(tone: Int): Double {
        var low = 0.0
        var high = chroma

        if (inGamut(Lab.polar(tone.toDouble(), high, hue))) low = high

        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2

            if (inGamut(Lab.polar(tone.toDouble(), middle, hue))) low = middle else high = middle
        }

        return low
    }
}
