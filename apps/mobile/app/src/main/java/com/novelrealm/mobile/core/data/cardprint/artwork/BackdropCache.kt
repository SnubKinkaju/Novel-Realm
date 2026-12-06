package com.novelrealm.mobile.core.data.cardprint.artwork

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.roundToInt

private const val KERNEL_WEIGHT = 4
private const val CACHE_COUNT = 12

/**
 * A source picture as a cache key, equal only to a key of the same live object: the identity hash alone may be given
 * again to a new bitmap once the first is collected, and a collected source matches nothing.
 */
internal class SourceIdentity(source: Any) {
    private val reference = WeakReference(source)
    private val hash = System.identityHashCode(source)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true

        val held = reference.get()

        return other is SourceIdentity && held != null && held === other.reference.get()
    }

    override fun hashCode(): Int = hash
}

private data class BlurKey(val source: SourceIdentity, val radius: Int, val width: Int, val height: Int,
    val averaged: Boolean)

/**
 * The blurred copies of the pictures, kept between scenes: a blur is a small bitmap the card scales up, so the stage,
 * the thumbnails and the export draw the same one.
 */
internal class BackdropCache {
    private val blurred = LruCache<BlurKey, Bitmap>(CACHE_COUNT)

    fun picture(source: Bitmap, area: BlurArea): Bitmap {
        if (area.radius <= 0) return source

        val key = BlurKey(SourceIdentity(source), area.radius, area.width.roundToInt(), area.height.roundToInt(),
            area.averaged)

        return synchronized(blurred) {
            blurred.get(key) ?: blur(source, area).also { blurred.put(key, it) }
        }
    }
}

/**
 * The blur of a picture drawn over [width] by [height] pixels. An [averaged] blur shrinks the picture by halves first,
 * so each of its few pixels is the mean of the area it stands for, as the room behind the forge needs.
 */
internal data class BlurArea(val radius: Int, val width: Float, val height: Float, val averaged: Boolean = false)

private fun blur(source: Bitmap, area: BlurArea): Bitmap {
    val scale = max(area.width / source.width, area.height / source.height)
    val factor = (scale / area.radius).coerceAtMost(1f)
    val width = (source.width * factor).roundToInt().coerceAtLeast(1)
    val height = (source.height * factor).roundToInt().coerceAtLeast(1)
    val shrunk = if (area.averaged) halved(source, width, height) else source
    val small = Bitmap.createScaledBitmap(shrunk, width, height, true)
    val pixels = IntArray(width * height)
    small.getPixels(pixels, 0, width, 0, 0, width, height)

    val across = IntArray(pixels.size) { i ->
        average(pixels[i - if (i % width > 0) 1 else 0], pixels[i], pixels[i + if (i % width < width - 1) 1 else 0])
    }

    val down = IntArray(pixels.size) { i ->
        average(
            across[(i - width).coerceAtLeast(i % width)],
            across[i],
            across[(i + width).coerceAtMost((height - 1) * width + i % width)],
        )
    }

    return Bitmap.createBitmap(down, width, height, Bitmap.Config.ARGB_8888)
}

/** [source] halved while it stays at least twice [width] by [height], each step a mean of four pixels. */
private fun halved(source: Bitmap, width: Int, height: Int): Bitmap {
    var shrunk = source

    while (shrunk.width >= width * 2 && shrunk.height >= height * 2) {
        shrunk = Bitmap.createScaledBitmap(shrunk, shrunk.width / 2, shrunk.height / 2, true)
    }

    return shrunk
}

private fun average(a: Int, b: Int, c: Int): Int {
    fun channel(component: (Int) -> Int): Int = (component(a) + 2 * component(b) + component(c)) / KERNEL_WEIGHT

    return Color.rgb(channel(Color::red), channel(Color::green), channel(Color::blue))
}
