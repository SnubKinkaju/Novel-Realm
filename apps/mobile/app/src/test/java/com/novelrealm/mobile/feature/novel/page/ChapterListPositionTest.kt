package com.novelrealm.mobile.feature.novel.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterListPositionTest {

    @Test
    fun aFarChapterIsReachedFromTwoScreensAwayWhicheverWayTheListGoes() {
        val down = glideStart(first = 0, target = 2700, visibleRows = 12)
        val up = glideStart(first = 2700, target = 3, visibleRows = 12)

        assertEquals(2676, down)
        assertEquals(27, up)
    }

    @Test
    fun aChapterWithinTwoScreensGlidesFromWhereTheListIs() {
        assertNull(glideStart(first = 100, target = 124, visibleRows = 12))
        assertNull(glideStart(first = 124, target = 100, visibleRows = 12))
    }
}
