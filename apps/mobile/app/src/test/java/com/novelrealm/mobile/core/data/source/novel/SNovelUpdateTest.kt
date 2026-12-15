package com.novelrealm.mobile.core.data.source.novel

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SNovelUpdateTest {

    @Test
    fun eachPartIsFetchedOnceHoweverOftenItIsAskedFor() = runTest {
        var detailFetches = 0
        var chapterFetches = 0
        val update = SNovelUpdate(
            novel = { SNovel(url = "/n", title = "Fetched ${++detailFetches}") },
            chapters = { List(++chapterFetches) { SChapter(url = "/n/$it", name = "") } },
        )

        val titles = List(3) { async { update.novel().title } }.awaitAll()

        update.chapters()
        update.chapters()

        assertEquals(listOf("Fetched 1", "Fetched 1", "Fetched 1"), titles)
        assertEquals(1, chapterFetches)
    }

    @Test
    fun aPartNotAskedForIsNeverFetched() = runTest {
        var chapterFetches = 0
        val update = SNovelUpdate(SNovel(url = "/n", title = "Known")) { chapterFetches++; emptyList() }

        assertEquals("Known", update.novel().title)
        assertEquals(0, chapterFetches)
    }

    @Test
    fun aFailedFetchIsTriedAgainOnTheNextCall() = runTest {
        var attempts = 0
        val update = SNovelUpdate(
            novel = { if (++attempts == 1) throw IOException("offline") else SNovel(url = "/n", title = "Second") },
            chapters = { emptyList() },
        )

        val first = runCatching { update.novel() }

        assertTrue(first.exceptionOrNull() is IOException)
        assertEquals("Second", update.novel().title)
    }
}
