package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.client.model.HeldEditionRequest
import com.novelrealm.mobile.core.data.library.FakeLibraryNewsApi
import com.novelrealm.mobile.core.data.library.editionIdOf
import com.novelrealm.mobile.core.data.library.editionNews
import com.novelrealm.mobile.core.data.library.followedEdition
import com.novelrealm.mobile.core.data.source.ListingSource
import com.novelrealm.mobile.core.data.source.SourceCalls
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val ACCOUNT = 7L
private const val HELD = 10
private const val READ_MILLIS = 1_000L
private val TODAY: Instant = Instant.parse("2026-12-14T09:00:00Z")
private val LISTED = (1..12).map { SChapter("/chapters/$it", "Chapter $it", it.toFloat()) }

class LibraryRefreshRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val api = FakeLibraryNewsApi()
    private val calls = SourceCalls()
    private val sheets = mutableListOf<SourceSheet>()
    private val sources = mutableMapOf<String, ListingSource>()
    private val settings = LibraryUpdateSettingsStore(InMemorySharedPreferences())

    // The server takes a report as it would: the chapters past the tenth become the news of the edition.
    private fun TestScope.repository(account: Long? = ACCOUNT): LibraryRefreshRepository {
        val io = StandardTestDispatcher(testScheduler)
        val clock = Clock.fixed(TODAY, ZoneOffset.UTC)
        val sites = EditionSiteCheck({ sources[it] }, { sheet ->
            val novel = api.library.first { it.edition.address == sheet.novel.url }
            val numbers = sheet.chapters.map { it.chapterNumber.toInt() }.filter { it > HELD }

            sheets += sheet
            api.news[novel.edition.id] = editionNews(novel.edition.id, *numbers.toIntArray())
            ReportedSheet(novel.novelId, novel.edition.id)
        }, clock.zone)

        return LibraryRefreshRepository(api, sites, LibraryUpdateStore({ folder.root }, io),
            settings, UpdateDevice({ account }, clock, io))
    }

    private fun source(name: String, millis: Long = 0, listed: List<SChapter> = LISTED) =
        ListingSource(name, listed, calls, millis).also { sources[name] = it }

    private suspend fun LibraryRefreshRepository.done() =
        (update(LibraryUpdateScope.Library, object : UpdateProgress {}) as LibraryUpdateOutcome.Done).result

    @Test
    fun theServerIsAskedFirstAndAnEditionCheckedLatelyIsTakenAsItHoldsIt() = runTest {
        source("lumiere", listed = LISTED.take(HELD))
        api.library = listOf(followedEdition(1, "Aube"), followedEdition(2, "Brume"))
        api.news[editionIdOf(1)] = editionNews(editionIdOf(1), 11).copy(recentlyChecked = true)

        val result = repository().done()

        assertEquals(listOf(HeldEditionRequest(editionIdOf(1), HELD), HeldEditionRequest(editionIdOf(2), HELD)),
            api.checks.first().editions)
        assertEquals(listOf("/novels/2"), calls.asked)
        assertEquals(listOf(UpdatedNovel(1, "Aube", listOf(FoundChapter(1011, 11, null, "Chapter 11")), false)),
            result.updated)
    }

    @Test
    fun theSitesAreReadFiveSourcesAtATimeAndOneNovelAtATimeWithinASource() = runTest {
        val names = (1..7).map { "site$it" }

        names.forEach { source(it, READ_MILLIS) }
        api.library = names.flatMapIndexed { index, name ->
            listOf(followedEdition(index * 2L + 1, "$name A", name), followedEdition(index * 2L + 2, "$name B", name))
        }

        val result = repository().done()

        assertEquals(listOf(5, 1, 14, 14), listOf(calls.mostAtOnce, calls.mostPerSource, result.checked, sheets.size))
    }

    @Test
    fun aReportGivesTheServerTheChaptersItLacksAndTheNewsCountFromTheLastOneTold() = runTest {
        source("lumiere")
        settings.update { it.copy(entryRestrictions = emptySet()) }
        api.library = listOf(followedEdition(1, "Aube"))

        val repository = repository()

        val first = repository.done()

        api.checks.clear()

        val second = repository.done()

        assertEquals(LISTED.drop(HELD), sheets.first().chapters)
        assertEquals(listOf(11, 12), first.updated.single().chapters.map { it.number })
        assertTrue(first.updated.single().foundHere)
        assertEquals(HeldEditionRequest(editionIdOf(1), 12), api.checks.first().editions.single())
        assertEquals(emptyList<UpdatedNovel>(), second.updated)
    }

    @Test
    fun anEditionThatJustReleasedIsSkippedUntilItsNextReleaseDrawsNear() = runTest {
        source("lumiere")
        api.library = listOf(followedEdition(1, "Aube"))

        val repository = repository()

        repository.done()

        val second = repository.done()

        assertEquals(listOf(0, 1), listOf(second.checked, second.skipped))
        assertEquals(1, sheets.size)
    }

    @Test
    fun theBackCatalogueOfAnEditionTheServerKnewNothingOfIsNotNews() = runTest {
        source("lumiere")
        api.library = listOf(followedEdition(1, "Aube").copy(latestChapterNumber = null))
        api.news[editionIdOf(1)] = editionNews(editionIdOf(1)).copy(chapterCount = null, latestNumber = null)

        val result = repository().done()

        assertEquals(emptyList<UpdatedNovel>(), result.updated)
        assertEquals(LISTED, sheets.single().chapters)
    }

    @Test
    fun aSiteThatFailsIsCountedAndTheOthersAreStillRead() = runTest {
        source("lumiere").failure = { url -> IOException("down").takeIf { url == "/novels/1" } }
        api.library = listOf(followedEdition(1, "Aube"), followedEdition(2, "Brume"), followedEdition(3, "Cendre", "x"))

        val result = repository().done()
        val failures = result.failures.associate { it.novelId to it.error::class }

        assertEquals(mapOf(1L to UpdateError.Site::class, 3L to UpdateError.SourceNotFound::class), failures)
        assertEquals(listOf("/novels/2"), sheets.map { it.novel.url })
    }

    @Test
    fun nothingIsReadWithoutAMemberSignedIn() = runTest {
        api.library = listOf(followedEdition(1, "Aube"))

        val outcome = repository(account = null).update(LibraryUpdateScope.Library, object : UpdateProgress {})

        assertEquals(LibraryUpdateOutcome.SignedOut, outcome)
        assertTrue(api.checks.isEmpty())
    }
}
