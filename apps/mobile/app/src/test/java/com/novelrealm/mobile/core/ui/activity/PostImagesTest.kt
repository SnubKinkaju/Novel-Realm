package com.novelrealm.mobile.core.ui.activity

import org.junit.Assert.assertEquals
import org.junit.Test

class PostImagesTest {
    @Test
    fun oneImageKeepsItsRatioBetweenFourFifthsAndTheWideBand() {
        assertEquals(1.5f, imagesRatio(listOf(1500 to 1000)), 0.001f)
        assertEquals(0.8f, imagesRatio(listOf(1000 to 3000)), 0.001f)
        assertEquals(1.91f, imagesRatio(listOf(4000 to 1000)), 0.001f)
    }

    @Test
    fun severalImagesShareTheGridOfFourThirds() {
        assertEquals(4f / 3f, imagesRatio(listOf(1000 to 3000, 4000 to 1000)), 0.001f)
        assertEquals(4f / 3f, imagesRatio(listOf(0 to 0)), 0.001f)
    }
}
