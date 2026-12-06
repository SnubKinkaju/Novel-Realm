package com.novelrealm.mobile.core.data.cardprint.composition

import kotlin.math.pow
import kotlin.math.roundToInt

internal object CardContrast {
    const val CHANNEL = 255
    const val ALPHA = 24
    private const val RED_LUMA = 0.2126
    private const val GREEN_LUMA = 0.7152
    private const val BLUE_LUMA = 0.0722
    private const val BLACK_OFFSET = 0.05
    const val GREEN = 8
    const val RED = 16
    private val linear = DoubleArray(CHANNEL + 1) {
        val value = it.toDouble() / CHANNEL

        if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    fun luminance(color: Int): Double =
        RED_LUMA * linear[color shr RED and CHANNEL] + GREEN_LUMA * linear[color shr GREEN and CHANNEL] +
            BLUE_LUMA * linear[color and CHANNEL]

    fun ratio(
        first: Double,
        second: Double,
    ): Double = (maxOf(first, second) + BLACK_OFFSET) / (minOf(first, second) + BLACK_OFFSET)

    fun mix(first: Int, second: Int, fraction: Float): Int {
        fun component(shift: Int): Int {
            val a = first shr shift and CHANNEL
            val b = second shr shift and CHANNEL

            return (a + (b - a) * fraction).roundToInt() shl shift
        }

        return (CHANNEL shl ALPHA) or component(RED) or component(GREEN) or component(0)
    }

    fun veil(ink: Int, background: Int, shield: Int, target: Double): Int {
        val foreground = luminance(ink)
        var low = 0
        var high = CHANNEL

        while (low < high) {
            val middle = (low + high) / 2
            val blended = mix(background, shield, middle.toFloat() / CHANNEL)

            if (ratio(foreground, luminance(blended)) >= target) high = middle else low = middle + 1
        }

        return low
    }
}
