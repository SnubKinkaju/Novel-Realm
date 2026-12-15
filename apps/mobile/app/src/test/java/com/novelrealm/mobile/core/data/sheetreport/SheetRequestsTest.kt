package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.ReportedChapterResponse
import com.novelrealm.client.model.SheetChapterRequest
import com.novelrealm.client.model.SheetReportResponse
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val JANUARY_FIRST_2026 = 1_767_225_600_000L

private fun sheetOf(novel: SNovel, chapters: List<SChapter> = emptyList()) = SourceSheet("alpha", "en", novel, chapters)

class SheetRequestsTest {

    @Test
    fun theFieldsOfTheNovelKeepWithinTheLimitsOfTheServer() {
        val genres = (1..40).map { "Genre $it" } + listOf(" ", "Genre 1", "G".repeat(120))
        val novel = SNovel("/novels/a", "T".repeat(300), thumbnailUrl = "http://alpha.example.org/c.jpg", author = " ",
            status = SNovel.Status.PUBLISHING_FINISHED, description = "D".repeat(10_001), genres = genres)

        val request = sheetOf(novel).requests().single()

        assertEquals(255, request.title.length)
        assertNull(request.author)
        assertNull(request.coverUrl)
        assertEquals(10_000, request.description?.length)
        assertEquals((1..30).map { "Genre $it" }, request.genres)
        assertEquals(NovelStatus.COMPLETED, request.status)
    }

    @Test
    fun aCoverWithoutSchemeIsAskedInHttpsAndAStatusTheServerDoesNotKnowLeavesItsOwn() {
        val novel = SNovel("/novels/a", "A", thumbnailUrl = "//alpha.example.org/c.jpg",
            status = SNovel.Status.ON_HIATUS)

        val request = sheetOf(novel).requests().single()

        assertEquals("https://alpha.example.org/c.jpg", request.coverUrl)
        assertNull(request.status)
        assertNull(request.genres)
        assertEquals(emptyList<SheetChapterRequest>(), request.chapters)
    }

    @Test
    fun aChapterGoesOldestFirstItsNumberRoundedToTwoDecimalsAndItsDateAsAnInstant() {
        val chapters = listOf(SChapter("/c/2", " ", 12.345f), SChapter("/c/1", "One", dateUpload = JANUARY_FIRST_2026))

        val sent = sheetOf(SNovel("/novels/a", "A"), chapters).requests().single().chapters

        assertEquals(listOf("/c/1", "/c/2"), sent.map { it.address })
        assertNull(sent.first().number)
        assertEquals("2026-01-01T00:00:00Z", sent.first().publishedAt)
        assertEquals(BigDecimal("12.35"), sent.last().number)
        assertNull(sent.last().name)
        assertNull(sent.last().publishedAt)
    }

    @Test
    fun aListPastTheLimitOfAnEditionKeepsItsOldestChaptersInCallsOfTwoThousand() {
        val chapters = (20_001 downTo 1).map { SChapter("/c/$it", "Chapter $it", it.toFloat()) }

        val calls = sheetOf(SNovel("/novels/a", "A"), chapters).requests()

        assertEquals(10, calls.size)
        assertTrue(calls.all { it.chapters.size == 2_000 && it.title == "A" })
        assertEquals("/c/20000", calls.last().chapters.last().address)
    }

    @Test
    fun aDecimalGoesOnTheWireAsANumberDigitForDigit() {
        val json = Json { serializersModule = SerializersModule { contextual(DecimalNumberSerializer) } }

        val written = json.encodeToString(SheetChapterRequest.serializer(),
            SheetChapterRequest("/c/1", number = BigDecimal("12.50")))

        assertTrue(written.contains("\"number\":12.50"))
        assertEquals(BigDecimal("12.50"), json.decodeFromString(SheetChapterRequest.serializer(), written).number)
    }

    @Test
    fun theAnswersGiveTheIdOfEachChapterByTheAddressTheServerKeeps() {
        val answers = listOf(
            SheetReportResponse(1, listOf(ReportedChapterResponse("/c/1", 1, 100, null)), true, 30, 12),
            SheetReportResponse(1, listOf(ReportedChapterResponse("/c/2", 2, 101, null)), false, 30, 12),
        )

        val sheet = answers.reportedSheet()

        assertEquals(100L, sheet.chapterIdOf("https://alpha.example.org/c/1"))
        assertEquals(101L, sheet.chapterIdOf("/c/2"))
        assertNull(sheet.chapterIdOf("/c/3"))
    }
}
