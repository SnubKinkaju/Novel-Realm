package com.novelrealm.mobile.core.ui.gif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GifRatioCacheTest {

    @Test
    fun aRecordedSizeGivesTheRatioOfItsGif() {
        val ratio = GifRatioCache.record("https://gif/tall.gif", width = 200f, height = 400f)

        assertEquals(0.5f, ratio)
        assertEquals(0.5f, GifRatioCache.ratioOf("https://gif/tall.gif"))
    }

    @Test
    fun anUnknownSizeIsNotRemembered() {
        assertNull(GifRatioCache.record("https://gif/broken.gif", width = 0f, height = 120f))
        assertNull(GifRatioCache.record("https://gif/broken.gif", width = Float.NaN, height = 120f))
        assertNull(GifRatioCache.ratioOf("https://gif/broken.gif"))
    }

    @Test
    fun anExtremeRatioIsShownWithinTheBoundsOfAPicture() {
        assertEquals(MIN_SHOWN_GIF_RATIO, shownGifRatio(0.1f))
        assertEquals(MAX_SHOWN_GIF_RATIO, shownGifRatio(8f))
        assertEquals(1.5f, shownGifRatio(1.5f))
    }
}
