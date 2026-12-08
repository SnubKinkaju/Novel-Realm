package com.novelrealm.mobile.core.data.cardprint.artwork

import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast.ALPHA
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast.CHANNEL
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast.GREEN
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast.RED
import com.novelrealm.mobile.core.data.cardprint.composition.PaletteRecipe
import kotlin.math.roundToInt

private const val OPAQUE_ENOUGH = 128
private const val SECOND_TONE = 0.35f

/** The main colours of a cover, most frequent first; [first] and [second] feed the ambiances. */
internal data class CoverPalette(val colors: List<Int>) {
    constructor(first: Int, second: Int) : this(listOf(first, second))

    val first: Int get() = colors.first()
    val second: Int get() = colors.getOrElse(1) { colors.first() }
}

private class Bucket(val key: Int) {
    var count = 0
    var red = 0
    var green = 0
    var blue = 0

    fun add(color: Int) {
        count++
        red += color shr RED and CHANNEL
        green += color shr GREEN and CHANNEL
        blue += color and CHANNEL
    }

    fun mean(): Int {
        fun channel(sum: Int, shift: Int): Int = (sum.toFloat() / count).roundToInt() shl shift

        return (CHANNEL shl ALPHA) or channel(red, RED) or channel(green, GREEN) or channel(blue, 0)
    }
}

internal fun coverPalette(pixels: IntArray, recipe: PaletteRecipe, fallback: CoverPalette, ivory: Int): CoverPalette {
    val bins = mutableMapOf<Int, Bucket>()
    val shift = Byte.SIZE_BITS - recipe.bits
    pixels.filter { it ushr ALPHA >= OPAQUE_ENOUGH }.forEach { color ->
        val red = (color shr RED and CHANNEL) shr shift
        val green = (color shr GREEN and CHANNEL) shr shift
        val blue = (color and CHANNEL) shr shift
        val key = (red shl (2 * recipe.bits)) or (green shl recipe.bits) or blue
        bins.getOrPut(key) { Bucket(key) }.add(color)
    }

    val ranked = bins.values.sortedWith(compareByDescending<Bucket> { it.count }.thenBy { it.key }).map { it.mean() }
    val first = ranked.firstOrNull() ?: return fallback
    val distance = recipe.minimumDistance * recipe.minimumDistance
    val chosen = mutableListOf(first)

    for (candidate in ranked.drop(1)) {
        if (chosen.size == recipe.count) break

        if (chosen.all { squaredDistance(it, candidate) >= distance }) chosen += candidate
    }

    if (chosen.size == 1) chosen += CardContrast.mix(first, ivory, SECOND_TONE)

    return CoverPalette(chosen)
}

private fun squaredDistance(first: Int, second: Int): Int = listOf(0, GREEN, RED).sumOf { bit ->
    val delta = (first shr bit and CHANNEL) - (second shr bit and CHANNEL)
    delta * delta
}
