package com.novelrealm.mobile.core.ui.gif

private const val MAX_REMEMBERED_GIFS = 256

internal const val MIN_SHOWN_GIF_RATIO = 0.5f

internal const val MAX_SHOWN_GIF_RATIO = 3f

/** Comments carry no GIF dimensions. Caching the measured ratio prevents a layout jump when reopening the thread. */
object GifRatioCache {

    private val ratios = object : LinkedHashMap<String, Float>(MAX_REMEMBERED_GIFS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>): Boolean =
            size > MAX_REMEMBERED_GIFS
    }

    @Synchronized
    fun ratioOf(url: String): Float? = ratios[url]

    @Synchronized
    fun record(url: String, width: Float, height: Float): Float? {
        val ratio = width / height

        if (!(width > 0f && height > 0f) || !ratio.isFinite()) return null

        ratios[url] = ratio

        return ratio
    }
}

internal fun shownGifRatio(ratio: Float): Float = ratio.coerceIn(MIN_SHOWN_GIF_RATIO, MAX_SHOWN_GIF_RATIO)
