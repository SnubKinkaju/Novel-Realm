package com.novelrealm.mobile.core.designsystem.tonal

private const val HUE_BINS = 36
private const val DEGREES_PER_BIN = 360.0 / HUE_BINS
private const val MIN_CHROMA = 12.0
private const val MIN_COLOURFUL_SHARE = 0.03
private const val ALPHA_SHIFT = 24
private const val OPAQUE_ENOUGH = 128

/** The colourful pixels of a picture, summed by hue: each weighs its chroma, so that vivid areas lead. */
private class HueHistogram {
    val weight = DoubleArray(HUE_BINS)
    val tone = DoubleArray(HUE_BINS)
    val a = DoubleArray(HUE_BINS)
    val b = DoubleArray(HUE_BINS)
    var opaque = 0
    var colourful = 0

    fun add(pixel: Int) {
        if (pixel ushr ALPHA_SHIFT < OPAQUE_ENOUGH) return

        opaque++

        val lab = labOf(pixel)

        if (lab.chroma < MIN_CHROMA) return

        val bin = (lab.hue / DEGREES_PER_BIN).toInt() % HUE_BINS

        colourful++
        weight[bin] += lab.chroma
        tone[bin] += lab.l * lab.chroma
        a[bin] += lab.a * lab.chroma
        b[bin] += lab.b * lab.chroma
    }

    /** The bin whose neighbourhood weighs the most, so that a hue split across two bins still wins. */
    fun leading(): Int = (0 until HUE_BINS).maxBy { bin -> neighbourhood(bin).sumOf { weight[it] } }

    fun mean(bin: Int): Lab {
        val bins = neighbourhood(bin)
        val total = bins.sumOf { weight[it] }

        return Lab(bins.sumOf { tone[it] } / total, bins.sumOf { a[it] } / total, bins.sumOf { b[it] } / total)
    }

    private fun neighbourhood(bin: Int) = listOf((bin + HUE_BINS - 1) % HUE_BINS, bin, (bin + 1) % HUE_BINS)
}

/**
 * The colour that best stands for a picture, to seed its scheme: the mean of the hue its most colourful pixels share.
 * Null when the picture is almost grey, as a black and white photo is: it has no colour to give.
 */
fun seedOf(pixels: IntArray): Int? {
    val histogram = HueHistogram()

    pixels.forEach(histogram::add)

    if (histogram.opaque == 0 || histogram.colourful < histogram.opaque * MIN_COLOURFUL_SHARE) return null

    return argbOf(histogram.mean(histogram.leading()))
}
