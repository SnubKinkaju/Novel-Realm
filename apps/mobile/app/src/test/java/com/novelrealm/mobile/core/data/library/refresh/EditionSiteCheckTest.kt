package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.mobile.core.data.library.editionIdOf
import com.novelrealm.mobile.core.data.library.editionNews
import com.novelrealm.mobile.core.data.library.followedEdition
import com.novelrealm.mobile.core.data.source.ListingSource
import com.novelrealm.mobile.core.data.source.SourceCalls
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SheetReporter
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val NOVEL = followedEdition(1, "Aube")
private val MONDAY: LocalDate = LocalDate.parse("2026-12-07")

class EditionSiteCheckTest {

    private val sheets = mutableListOf<SourceSheet>()
    private val reporter = SheetReporter { sheet ->
        sheets += sheet
        ReportedSheet(NOVEL.novelId, NOVEL.edition.id)
    }

    private fun chapter(number: Int, day: LocalDate? = null) = SChapter("/chapters/$number", "Chapter $number",
        number.toFloat(), dateUpload = day?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0)

    private fun unnumbered(url: String) = SChapter(url, name = "")

    private fun check(listed: List<SChapter>, sheetReporter: SheetReporter = reporter) =
        EditionSiteCheck({ key -> ListingSource(key, listed, SourceCalls()).takeIf { key == "lumiere" } },
            sheetReporter, ZoneOffset.UTC)

    @Test
    fun aSiteNoSourceReadsFailsAsMihonsSourceNotFound() = runTest {
        val result = check(listOf(chapter(1))).check(followedEdition(2, "Brume", "gone"), null, details = false)

        assertEquals(SiteCheck.Failed(UpdateError.SourceNotFound), result)
        assertTrue(sheets.isEmpty())
    }

    @Test
    fun aSiteListingNoChapterFailsWithoutAReport() = runTest {
        val result = check(emptyList()).check(NOVEL, null, details = false)

        assertEquals(SiteCheck.Failed(UpdateError.NoChapters), result)
        assertTrue(sheets.isEmpty())
    }

    @Test
    fun theReportCarriesTheDetailsOnlyWhenAskedAndTheDaysTheChaptersCameOut() = runTest {
        val listed = listOf(chapter(1), chapter(2, MONDAY))

        val plain = check(listed).check(NOVEL, null, details = false)
        val detailed = check(listed).check(NOVEL, null, details = true)

        assertEquals(listOf(SiteCheck.Reported(listOf(MONDAY)), SiteCheck.Reported(listOf(MONDAY))),
            listOf(plain, detailed))
        assertEquals(listOf(null, "Read on lumiere"), sheets.map { it.novel.description })
        assertEquals(listOf("lumiere", "fr"), listOf(sheets.first().siteKey, sheets.first().language))
    }

    @Test
    fun aSheetTheServerDidNotTakeFails() = runTest {
        val result = check(listOf(chapter(1)), { null }).check(NOVEL, null, details = false)

        assertEquals(SiteCheck.Failed(UpdateError.NotReported), result)
    }

    @Test
    fun onlyTheChaptersPastTheLatestTheServerHoldsAreSentWhenTheCountsAgree() {
        val listed = (1..12).map { chapter(it) }
        val held = editionNews(editionIdOf(1))

        assertEquals(listOf(11f, 12f), unheld(listed, held).map { it.chapterNumber })
        assertEquals(listed, unheld(listed, held.copy(chapterCount = 8)))
        assertEquals(listed, unheld(listed, null))
    }

    @Test
    fun aChapterInsertedBeforeTheFirstOfASourceWithoutNumbersIsSent() {
        val listed = (10 downTo 1).map { unnumbered("/parts/$it") } + unnumbered("/parts/announcement")

        val sent = unheld(listed, editionNews(editionIdOf(1)))

        assertTrue(sent.any { it.url == "/parts/announcement" })
    }

    @Test
    fun aChapterPublishedAsAnotherIsWithdrawnOnASourceWithoutNumbersIsSent() {
        val listed = listOf(unnumbered("/parts/11")) + (10 downTo 1).filter { it != 5 }.map { unnumbered("/parts/$it") }

        val sent = unheld(listed, editionNews(editionIdOf(1)))

        assertTrue(sent.any { it.url == "/parts/11" })
    }
}
