package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.RECORDED_READ
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.sitetext.chikariFirstChapter
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val NOVEL = SNovel("/novels/$RECORDED_SLUG", "I Shall Seal the Heavens")

/** Older than what a site gave stands in for it. */
private const val SITE_AGE = 20 * 60_000L

private val FIRST_PAGE = listOf(SChapter("/novels/$RECORDED_SLUG/3", "Chapter 3", 3f))
private val SECOND_PAGE = listOf(SChapter("/novels/$RECORDED_SLUG/2", "Chapter 2", 2f))

/** [source], whose chapter list comes in two pages, the second failing with [failure] when given; [asked] counts. */
private class PagedSource(source: CatalogueSource, private val failure: IOException? = null) :
    CatalogueSource by source {

    var asked = 0
        private set

    override fun getChapterPages(novel: SNovel): Flow<List<SChapter>> = flow {
        asked++
        emit(FIRST_PAGE)
        failure?.let { throw it }
        emit(SECOND_PAGE)
    }
}

class SourceNovelRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "fr")

    private var time = 0L

    private lateinit var extensions: ExtensionsFixture

    private suspend fun TestScope.repository(): Pair<SourceNovelRepository, CatalogueSource> {
        val dispatcher = StandardTestDispatcher(testScheduler)

        extensions = ExtensionsFixture(listOf(TestSite("lumiere", "Lumière", "fr")), folder.root, dispatcher)

        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)
        val browse = SourceBrowseRepository(registry, extensions.index, preferences, dispatcher)

        extensions.index.load()
        preferences.setExtensionAdded("lumiere", added = true)
        runCurrent()

        return SourceNovelRepository(browse, registry, dispatcher, backgroundScope) { time } to
            registry.getCatalogueSources().single()
    }

    @Test
    fun aNovelOpenedAgainIsDrawnFromWhatTheSiteGaveWithoutAskingItAgain() = runTest {
        val (repository, source) = repository()

        repository.details(source, NOVEL)
        repository.chapters(source, NOVEL)

        val asked = extensions.site.paths.size
        val details = repository.details(source, NOVEL).getOrThrow()
        val chapters = repository.chapters(source, NOVEL).getOrThrow()

        assertEquals(SNovel.Status.COMPLETED, details.status)
        assertEquals(3, chapters.size)
        assertEquals(asked, extensions.site.paths.size)
    }

    @Test
    fun aNovelOpenedAgainLaterAsksTheSiteAgain() = runTest {
        val (repository, source) = repository()

        repository.chapters(source, NOVEL)

        val asked = extensions.site.paths.size

        time += SITE_AGE
        repository.chapters(source, NOVEL)

        assertTrue(extensions.site.paths.size > asked)
    }

    @Test
    fun theTextOfAChapterTappedIsReadFromTheSiteRightAway() = runTest {
        val (repository, source) = repository()
        val oldest = repository.chapters(source, NOVEL).getOrThrow().last()

        val text = repository.readAhead(source, oldest)

        assertEquals(chikariFirstChapter(), text.await())
        assertTrue(RECORDED_READ in extensions.site.paths)
    }

    @Test
    fun theDetailsAndTheChaptersComeFromTheSite() = runTest {
        val (repository, source) = repository()

        val details = repository.details(source, NOVEL).getOrThrow()
        val chapters = repository.chapters(source, NOVEL).getOrThrow()

        assertEquals(SNovel.Status.COMPLETED, details.status)
        assertEquals(listOf("Action", "Fantasy"), details.genres)
        assertEquals(3, chapters.size)
        assertEquals("https://lumiere.example.org/novels/$RECORDED_SLUG", repository.novelUrl(source, NOVEL))
    }

    @Test
    fun aNovelTheSiteDoesNotKnowFailsWithoutThrowing() = runTest {
        val (repository, source) = repository()

        val failure = repository.details(source, SNovel("/novels/unknown", "Unknown")).exceptionOrNull()

        assertTrue(failure is IOException)
    }

    @Test
    fun theSheetCarriesTheSiteKeyAndItsLanguageWhileASourceOfNoSiteHasNone() = runTest {
        val (repository, source) = repository()
        val chapters = repository.chapters(source, NOVEL).getOrThrow()
        val unknown = object : CatalogueSource by source {
            override val id = -1L
        }

        val sheet = repository.sheet(source, NOVEL, chapters)

        assertEquals(SourceSheet("lumiere", "fr", NOVEL, chapters), sheet)
        assertEquals(3, sheet?.chapters?.size)
        assertNull(repository.sheet(unknown, NOVEL, chapters))
    }

    @Test
    fun theChaptersArriveAsTheSiteGivesThemThenWholeAndKeptForThePageOpenedAgain() = runTest {
        val (repository, site) = repository()
        val source = PagedSource(site)

        val updates = repository.chapterUpdates(source, NOVEL).toList()
        val again = repository.chapterUpdates(source, NOVEL).toList()
        val whole = FIRST_PAGE + SECOND_PAGE
        val arriving = listOf(SiteChapters(FIRST_PAGE, complete = false), SiteChapters(whole, complete = false))

        assertEquals(arriving + SiteChapters(whole, complete = true), updates)
        assertEquals(listOf(SiteChapters(whole, complete = true)), again)
        assertEquals(1, source.asked)
        assertEquals(whole, repository.chapters(source, NOVEL).getOrThrow())
    }

    @Test
    fun aSiteThatFailsAfterAPageKeepsWhatArrivedAndIsAskedAgainNextTime() = runTest {
        val (repository, site) = repository()
        val failure = IOException("The site went away")
        val source = PagedSource(site, failure)

        val last = repository.chapterUpdates(source, NOVEL).toList().last()

        repository.chapterUpdates(source, NOVEL).toList()

        assertEquals(FIRST_PAGE, last.chapters)
        assertFalse(last.complete)
        assertEquals(failure.message, (last.failure as? IOException)?.message)
        assertEquals(2, source.asked)
    }

    @Test
    fun aListTheSiteGaveWholeEarlierComesAtOnceWithoutAskingTheSite() = runTest {
        val (repository, source) = repository()
        val chapters = repository.chapters(source, NOVEL).getOrThrow()
        val asked = extensions.site.paths.size

        val updates = repository.chapterUpdates(source, NOVEL).toList()

        assertEquals(listOf(SiteChapters(chapters, complete = true)), updates)
        assertEquals(asked, extensions.site.paths.size)
    }

    @Test
    fun aSiteOfOneAnswerGivesItsListThenSaysItIsWhole() = runTest {
        val (repository, source) = repository()

        val updates = repository.chapterUpdates(source, NOVEL).toList()

        assertEquals(listOf(false, true), updates.map { it.complete })
        assertEquals(3, updates.last().chapters.size)
    }
}
