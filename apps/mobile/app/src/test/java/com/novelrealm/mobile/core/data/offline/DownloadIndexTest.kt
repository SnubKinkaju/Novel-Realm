package com.novelrealm.mobile.core.data.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadIndexTest {

    @Test
    fun theIndexScansTheDeviceOnceAndAnswersFromMemory() {
        var scans = 0
        val index = DownloadIndex {
            scans++
            mapOf(1L to setOf(10L, 11L))
        }

        index.load()
        index.load()

        assertEquals(1, scans)
        assertTrue(index.isDownloaded(10L))
        assertEquals(2, index.count(1L))
        assertEquals(1L, index.novelOf(11L))
    }

    @Test
    fun aNovelLeftWithoutChaptersLeavesTheIndex() {
        val index = DownloadIndex { emptyMap() }

        index.added(2L, 20L)
        index.removed(2L, listOf(20L))

        assertFalse(index.isDownloaded(20L))
        assertEquals(emptyMap<Long, Set<Long>>(), index.chapters.value)
    }
}
