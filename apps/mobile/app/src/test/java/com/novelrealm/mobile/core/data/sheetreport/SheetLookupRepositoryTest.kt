package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import java.io.IOException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SOURCE = 1L
private const val NO_SITE = 2L
private const val FIVE_MINUTES = 5 * 60_000L
private const val GATHERED_MILLIS = 1_000L

/** Lets the rows that show together gather, then their calls go: the lookup asks from a background scope. */
private fun TestScope.settle() {
    advanceTimeBy(GATHERED_MILLIS)
    runCurrent()
}

private fun pages(numbers: IntRange) = numbers.map { SourcePage(SOURCE, "https://alpha.example.org/novels/$it") }

class SheetLookupRepositoryTest {

    private val api = FakeSheetApi()
    private var now = 0L

    private fun TestScope.lookup() =
        SheetLookupRepository(api, { id -> "alpha".takeIf { id == SOURCE } }, backgroundScope) { now }

    @Test
    fun thePagesAskedTogetherGoInCallsOfFiftyUnderTheirAddressOnTheSite() = runTest {
        val lookup = lookup()

        lookup.lookUp(pages(1..70))
        lookup.lookUp(pages(71..120))
        settle()

        assertEquals(listOf(50, 50, 20), api.lookups.map { it.propertyEntries.size })
        assertEquals("/novels/1", api.lookups.first().propertyEntries.first().address)
        assertEquals("alpha", api.lookups.first().propertyEntries.first().source)
    }

    @Test
    fun aPageAskedLatelyIsAskedAgainOnlyOnceFiveMinutesPassed() = runTest {
        val lookup = lookup()

        lookup.lookUp(pages(1..2))
        settle()
        lookup.lookUp(pages(1..3))
        settle()
        now += FIVE_MINUTES
        lookup.lookUp(pages(1..1))
        settle()

        assertEquals(listOf(2, 1, 1), api.lookups.map { it.propertyEntries.size })
        assertEquals("/novels/3", api.lookups[1].propertyEntries.single().address)
    }

    @Test
    fun theAnswerMarksThePagesTheServerKnowsAndASourceWithoutSiteIsNotAsked() = runTest {
        val lookup = lookup()

        api.onLookup = { listOf(api.known("alpha", "/novels/2", readers = 4, rating = 4.5)) }
        lookup.lookUp(pages(1..3) + SourcePage(NO_SITE, "/novels/9"))
        settle()

        assertEquals(mapOf(pages(2..2).single() to KnownNovel(12, 30, 4.5, 1, 4)), lookup.known.value)
        assertEquals(3, api.lookups.single().propertyEntries.size)
    }

    @Test
    fun aFailedLookupIsAskedAgainTheNextTimeItsPagesShow() = runTest {
        val lookup = lookup()

        api.onLookup = { throw IOException("offline") }
        lookup.lookUp(pages(1..1))
        settle()
        api.onLookup = { emptyList() }
        lookup.lookUp(pages(1..1))
        settle()

        assertEquals(2, api.lookups.size)
        assertTrue(lookup.known.value.isEmpty())
    }

    @Test
    fun aReportedPageIsKnownAtOnceAndAPageAskedNowGoesAlone() = runTest {
        val lookup = lookup()
        val reported = pages(1..1).single()

        lookup.remember(reported, ReportedSheet(12, 30))

        assertEquals(KnownNovel(12, 30), lookup.lookUpNow(reported))
        assertTrue(api.lookups.isEmpty())

        api.onLookup = { listOf(api.known("alpha", "/novels/2")) }

        assertEquals(KnownNovel(12, 30), lookup.lookUpNow(pages(2..2).single()))
        assertEquals(1, api.lookups.single().propertyEntries.size)
    }

    @Test
    fun aLongBrowseKeepsTheLastTwoThousandPagesKnownAndAsksAForgottenOneAgain() = runTest {
        val lookup = lookup()

        api.onLookup = { request -> request.propertyEntries.map { api.known(it.source, it.address) } }
        lookup.lookUp(pages(1..2_050))
        settle()

        val asked = api.lookups.size

        lookup.lookUp(pages(1..1) + pages(2_050..2_050))
        settle()

        assertEquals(2_000, lookup.known.value.size)
        assertTrue(pages(1..1).single() in lookup.known.value)
        assertTrue(pages(51..51).single() !in lookup.known.value)
        assertEquals("/novels/1", api.lookups.drop(asked).single().propertyEntries.single().address)
    }
}
