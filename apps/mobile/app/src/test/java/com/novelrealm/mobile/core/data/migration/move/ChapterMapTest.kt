package com.novelrealm.mobile.core.data.migration.move

import com.novelrealm.client.model.ChapterPairRequest
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ReadChapterResponse
import com.novelrealm.mobile.core.data.source.novel.SChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

private fun read(id: Long, ordinal: Int, number: String? = null) = ReadChapterResponse(bookmarked = false,
    chapterNumber = ordinal, id = id, read = true, sourceNumber = number?.let(::BigDecimal), title = "")

private fun held(id: Long, ordinal: Int, address: String?) = ChapterResponse(address = address,
    chapterNumber = ordinal, createdAt = "2026-12-01T10:00:00Z", editionId = 2, id = id, novelId = 2, title = "",
    publishedAt = null)

class ChapterMapTest {

    @Test
    fun chaptersPairByTheNumberTheirSourcesGive() {
        val target = listOf(TargetChapter(101, 1, 1f), TargetChapter(102, 2, 2.5f), TargetChapter(103, 3, 3f))

        val map = chapterMap(listOf(read(11, 1, "1"), read(12, 4, "2.5"), read(13, 5, "7")), target)

        assertEquals(setOf(ChapterPairRequest(11, 101), ChapterPairRequest(12, 102)), map.toSet())
    }

    @Test
    fun withoutANumberThePlaceInTheEditionPairs() {
        val target = listOf(TargetChapter(101, 1, null), TargetChapter(102, 2, null))

        assertEquals(listOf(ChapterPairRequest(12, 102)), chapterMap(listOf(read(12, 2)), target))
    }

    @Test
    fun aChapterOfTheNewEditionTakesOneChapterOnly() {
        val target = listOf(TargetChapter(101, 1, 1f), TargetChapter(102, 2, 1f))

        val map = chapterMap(listOf(read(11, 1, "1"), read(12, 2, "1")), target)

        assertEquals(listOf(ChapterPairRequest(11, 101)), map)
    }

    @Test
    fun pastTheBoundTheHighestNumbersStay() {
        val count = MAX_MAPPED_CHAPTERS + 10
        val target = (1..count).map { TargetChapter(1_000L + it, it, it.toFloat()) }
        val reading = (1..count).map { read(it.toLong(), it, "$it") }

        val map = chapterMap(reading, target)

        assertEquals(MAX_MAPPED_CHAPTERS, map.size)
        assertEquals(count.toLong(), map.first().fromChapterId)
        assertFalse(map.any { it.fromChapterId <= 10L })
    }

    @Test
    fun theChaptersHeldTakeTheNumbersTheSourceListsAtTheirAddress() {
        val listed = listOf(SChapter("https://alpha.example.org/novels/x/1", "One", 1f),
            SChapter("/novels/x/2?part=b", "Two", 2.5f), SChapter("/novels/x/3", "Three"))

        val chapters = targetChapters(listOf(held(101, 1, "/novels/x/1"), held(102, 2, "/novels/x/2?part=b"),
            held(103, 3, "/novels/x/3"), held(104, 4, null)), listed)

        assertEquals(listOf(1f, 2.5f, null, null), chapters.map { it.sourceNumber })
    }

    @Test
    fun anAddressIsComparedRelativeToItsSite() {
        assertTrue(sameAddress("https://alpha.example.org/novels/x?y=1", "/novels/x?y=1"))
        assertTrue(sameAddress("//alpha.example.org/novels/x", "/novels/x"))
        assertFalse(sameAddress("https://alpha.example.org/novels/x", "/novels/y"))
        assertEquals("/", relativeAddress("https://alpha.example.org"))
    }
}
