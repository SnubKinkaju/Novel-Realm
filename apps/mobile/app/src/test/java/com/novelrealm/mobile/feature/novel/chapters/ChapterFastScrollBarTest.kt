package com.novelrealm.mobile.feature.novel.chapters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DELTA = 0.001f

/** A hundred items of 50 px under a track of 1000 px: 4000 px to scroll, and 900 px for the thumb to travel. */
private val Geometry = FastScrollGeometry(averageItemSize = 50f, itemCount = 100, trackArea = 1000f, thumbLength = 100f)

class ChapterFastScrollBarTest {

    @Test
    fun theThumbFollowsTheScrolledShareOfTheList() {
        assertEquals(0f, Geometry.thumbOffsetFor(firstVisibleIndex = 0, firstVisibleOffset = 0), DELTA)
        assertEquals(450f, Geometry.thumbOffsetFor(firstVisibleIndex = 40, firstVisibleOffset = 0), DELTA)
        assertEquals(900f, Geometry.thumbOffsetFor(firstVisibleIndex = 95, firstVisibleOffset = 0), DELTA)
    }

    @Test
    fun aThumbPositionAimsAtAnItemAndAnOffsetWithinIt() {
        assertEquals(ScrollTarget(index = 0, offset = 0), Geometry.scrollTargetFor(thumbOffset = 0f))
        assertEquals(ScrollTarget(index = 22, offset = 11), Geometry.scrollTargetFor(thumbOffset = 250f))
        assertEquals(ScrollTarget(index = 80, offset = 0), Geometry.scrollTargetFor(thumbOffset = 2000f))
    }

    @Test
    fun noItemSizeGivesNoTarget() {
        assertNull(Geometry.copy(averageItemSize = 0f).scrollTargetFor(thumbOffset = 100f))
    }

    @Test
    fun aListShorterThanTheTrackKeepsAPositiveTravel() {
        val short = FastScrollGeometry(averageItemSize = 50f, itemCount = 4, trackArea = 50f, thumbLength = 100f)

        assertEquals(1f, short.trackLength, DELTA)
        assertEquals(1f, short.thumbOffsetFor(firstVisibleIndex = 3, firstVisibleOffset = 0), DELTA)
    }
}
