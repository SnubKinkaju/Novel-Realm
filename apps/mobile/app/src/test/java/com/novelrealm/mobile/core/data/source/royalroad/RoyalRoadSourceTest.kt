package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.LoopbackSite
import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.RateLimitInterceptor
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.registry.SourceFactory
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimit
import com.novelrealm.mobile.core.sitenetwork.sites.BrowserCheckException
import java.io.File
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal const val FICTION = "/fiction/900101"
internal const val FICTION_PAGE = "$FICTION/the-copper-lantern"
internal const val FIRST_CHAPTER = "$FICTION/chapter/9001011"
internal const val FIRST_CHAPTER_PAGE = "$FICTION_PAGE/chapter/9001011/1-a-lantern-is-lit"
private const val CHECKED_CHAPTER = "$FICTION/chapter/9001012"
internal const val CHECKED_CHAPTER_PAGE = "$FICTION_PAGE/chapter/9001012/2-the-road-part-1-dust"

internal val ROYAL_ROAD = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "royalroad",
    name = "Royal Road",
    language = "en",
    baseUrl = "https://www.royalroad.com",
    kotlin = "RoyalRoad",
)

/**
 * royalroad.com as recorded under src/test/resources/extensions/royalroad, its texts synthetic: a fiction and its
 * chapters answer at their bare address and at the one with the slugs of their titles, as the site does after its
 * redirect.
 */
internal fun recordedSite(request: Request): SiteAnswer? = when (request.url.encodedPath) {
    "/fictions/weekly-popular" -> SiteAnswer(recorded("royalroad/popular.html"))
    "/fictions/latest-updates" -> SiteAnswer(recorded("royalroad/latest.html"))
    "/fictions/search" -> SiteAnswer(recorded("royalroad/search.html"))
    FICTION, FICTION_PAGE -> SiteAnswer(recorded("royalroad/fiction.html"))
    FIRST_CHAPTER, FIRST_CHAPTER_PAGE, "/fiction/chapter/9001011" -> SiteAnswer(recorded("royalroad/chapter.html"))
    CHECKED_CHAPTER, CHECKED_CHAPTER_PAGE -> SiteAnswer(recorded("royalroad/anubis.html"))
    else -> null
}

class RoyalRoadSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val filterScope = CoroutineScope(Job())

    private fun source(site: SiteStub) =
        RoyalRoadSource(ROYAL_ROAD, site.client, FilterDataCache(File(folder.root, "royalroad.json"), filterScope))

    @Test
    fun thePopularNovelsAreThoseOfTheWeekWithTheirCoverAndStatus() = runTest {
        val site = SiteStub(::recordedSite)

        val page = source(site).getPopularNovel(2)

        assertEquals(listOf("/fictions/weekly-popular?page=2"), site.paths)
        assertEquals(listOf(FICTION, "/fiction/900102", "/fiction/900103"), page.novels.map { it.url })
        assertEquals(listOf("The Copper Lantern", "A Map of Quiet Rivers", "Seven Doors North"),
            page.novels.map { it.title })
        assertEquals("https://www.royalroadcdn.com/public/covers-large/900101-the-copper-lantern.webp?time=1680859344",
            page.novels.first().thumbnailUrl)
        assertEquals(List(3) { SNovel.Status.ONGOING }, page.novels.map { it.status })
        assertTrue(page.hasNextPage)
    }

    @Test
    fun theLatestUpdatesLeaveTheCoverOfTheSiteForAFictionWithoutOne() = runTest {
        val site = SiteStub(::recordedSite)

        val page = source(site).getLatestUpdates(1)

        assertEquals(listOf("/fictions/latest-updates?page=1"), site.paths)
        assertEquals(listOf("/fiction/900104", "/fiction/900105"), page.novels.map { it.url })
        assertNull(page.novels.last().thumbnailUrl)
    }

    @Test
    fun aSearchSendsItsTitleAndEveryFilterTheMemberSet() = runTest {
        val site = SiteStub(::recordedSite)
        val filters = royalRoadFilters(
            SearchTags(
                genres = listOf(SiteTag("fantasy", "Fantasy"), SiteTag("horror", "Horror")),
                tags = listOf(SiteTag("litrpg", "LitRPG")),
                warnings = listOf(SiteTag("profanity", "Profanity")),
            ),
        )

        val tags = filters.filterIsInstance<TagGroup>().flatMap { it.state }

        filters.filterIsInstance<KeywordFilter>().single().state = " dragon "
        filters.filterIsInstance<AuthorFilter>().single().state = "Ann"
        filters.filterIsInstance<OrderFilter>().single().state = Filter.Sort.Selection(2, ascending = true)
        filters.filterIsInstance<StatusFilter>().single().state.filter { it.value in setOf("ONGOING", "STUB") }
            .forEach { it.state = true }
        filters.filterIsInstance<TypeFilter>().single().state = 2
        tags.filter { it.slug in setOf("fantasy", "litrpg") }.forEach { it.state = Filter.TriState.STATE_INCLUDE }
        tags.filter { it.slug in setOf("horror", "profanity") }.forEach { it.state = Filter.TriState.STATE_EXCLUDE }
        filters.filterIsInstance<BoundFilter>().forEach { it.state = BOUNDS.getValue(it.parameter) }

        val page = source(site).getSearchNovel(1, " lantern ", filters)

        assertEquals(
            listOf(
                "/fictions/search?page=1&title=lantern&keyword=dragon&author=Ann&orderBy=rating&dir=asc" +
                    "&status=ONGOING&status=STUB&type=fanfiction&tagsAdd=fantasy&tagsAdd=litrpg" +
                    "&tagsRemove=horror&tagsRemove=profanity&minPages=100&minRating=4.5&globalFilters=false",
            ),
            site.paths,
        )

        assertEquals(listOf(SNovel.Status.COMPLETED, SNovel.Status.ON_HIATUS), page.novels.map { it.status })
        assertTrue(page.hasNextPage)
    }

    @Test
    fun aSearchWithoutFiltersSendsItsTitleAlone() = runTest {
        val site = SiteStub(::recordedSite)

        source(site).getSearchNovel(3, "lantern", FilterList())

        assertEquals(listOf("/fictions/search?page=3&title=lantern&globalFilters=false"), site.paths)
    }

    @Test
    fun anAddressOfTheSitePastedInTheSearchOpensItsFiction() = runTest {
        val site = SiteStub(::recordedSite)
        val chapterAddress = "https://royalroad.com/fiction/900101/the-copper-lantern/chapter/9001011/a-lantern-is-lit"

        val page = source(site).getSearchNovel(1, chapterAddress, FilterList())
        val elsewhere = source(site).getSearchNovel(1, "https://example.org/fiction/900101", FilterList())

        assertEquals(listOf(FICTION_PAGE), site.paths)
        assertEquals(listOf(FICTION), page.novels.map { it.url })
        assertEquals("The Copper Lantern", page.novels.single().title)
        assertTrue(elsewhere.novels.isEmpty())
    }

    @Test
    fun theDetailsNameTheAuthorTheTagsTheStatusAndTheSynopsis() = runTest {
        val site = SiteStub(::recordedSite)

        val novel = source(site).getNovelDetails(SNovel(url = FICTION, title = "Listed title"))

        assertEquals(listOf(FICTION), site.paths)
        assertEquals(FICTION, novel.url)
        assertEquals("The Copper Lantern", novel.title)
        assertEquals("Synthetic Author", novel.author)
        assertEquals(SNovel.Status.COMPLETED, novel.status)
        assertEquals(listOf("Mystery", "Slice of Life", "Magic", "Cozy"), novel.genres)
        assertEquals(
            listOf(
                "A synthetic synopsis written for the tests.",
                "Its second paragraph.",
                "A third line",
                "broken in two.",
            ).joinToString("\n\n"),
            novel.description,
        )

        assertEquals("https://www.royalroadcdn.com/public/covers-full/900101-the-copper-lantern.webp?time=1755608501",
            novel.thumbnailUrl)
        assertTrue(novel.initialized)
    }

    @Test
    fun theChaptersComeNewestFirstNumberedByTheirTitlesWithTheLockedOnesMarked() = runTest {
        val site = SiteStub(::recordedSite)

        val chapters = source(site).getChapterList(SNovel(url = FICTION, title = ""))

        assertEquals((5 downTo 1).map { "$FICTION/chapter/900101$it" }, chapters.map { it.url })
        assertEquals(listOf(5f, 4f, 2.11f, 2.1f, 1f), chapters.map { it.chapterNumber })
        assertEquals("2. The Road [Part 1]; Dust", chapters[3].name)
        assertEquals("""Interlude: "Quotes" and \ slashes""", chapters[2].name)
        assertEquals(listOf(true, true, false, false, false), chapters.map { it.isLocked })
        assertEquals(Instant.parse("2021-03-04T08:15:21Z").toEpochMilli(), chapters.last().dateUpload)
    }

    @Test
    fun theDetailsAndTheChaptersComeFromOnePage() = runTest {
        val site = SiteStub(::recordedSite)
        val update = source(site).getNovelUpdate(SNovel(url = FICTION, title = ""), emptyList(), true, true)

        update.novel()
        update.chapters()

        assertEquals(listOf(FICTION), site.paths)
    }

    @Test
    fun theTextOfAChapterKeepsItsParagraphsWithoutTheLineThePageHides() = runTest {
        val site = SiteStub(::recordedSite)

        val text = source(site).getChapterText(SChapter(url = FIRST_CHAPTER, name = "1. A Lantern Is Lit"))
        val lines = text.lines()

        assertEquals(listOf(FICTION, FIRST_CHAPTER_PAGE), site.paths)
        assertEquals(listOf("Chapter One", "A Lantern Is Lit"), lines.take(2))
        assertEquals(7, lines.size)
        assertEquals("The last paragraph ends the synthetic chapter.", lines.last())
        assertFalse(text.contains("Decoy"))
        assertFalse(text.contains("note from the author"))
    }

    @Test
    fun aLockedChapterFailsAtOnceWithoutARequest() = runTest {
        val site = SiteStub(::recordedSite)
        val chapter = SChapter(url = "$FICTION/chapter/9001014", name = "4. Advance Chapter").markedLocked()

        val failure = runCatching { source(site).getChapterText(chapter) }.exceptionOrNull()

        assertEquals("https://www.royalroad.com$FICTION/chapter/9001014",
            (failure as? ChapterTextException.Locked)?.url)
        assertTrue(site.paths.isEmpty())
    }

    @Test
    fun theCheckOfAnubisSendsTheMemberToTheWebViewRatherThanReadingAnEmptyPage() = runTest {
        val checked = SiteStub { SiteAnswer(recorded("royalroad/anubis.html")) }

        val chapter = runCatching { source(SiteStub(::recordedSite)).getChapterText(SChapter(CHECKED_CHAPTER, "")) }
        val list = runCatching { source(checked).getPopularNovel(1) }

        assertEquals("https://www.royalroad.com$CHECKED_CHAPTER_PAGE",
            (chapter.exceptionOrNull() as? BrowserCheckException)?.url)
        assertTrue(list.exceptionOrNull() is BrowserCheckException)
    }

    @Test
    fun aChapterPageWithoutItsTextIsAnErrorRatherThanAnEmptyChapter() = runTest {
        val blank = SiteStub { SiteAnswer("""<div class="chapter-inner chapter-content"><p> </p></div>""") }
        val empty = SiteStub { SiteAnswer("""<div class="portlet light chapter"></div>""") }
        val chapter = SChapter(url = FIRST_CHAPTER, name = "")

        val withoutText = runCatching { source(blank).getChapterText(chapter) }.exceptionOrNull()
        val missing = runCatching { source(empty).getChapterText(chapter) }.exceptionOrNull()

        assertTrue(withoutText is ChapterTextException.Missing)
        assertTrue(missing is ChapterTextException.Missing)
    }

    @Test
    fun theTagsOfTheSearchFormAreFetchedOnceThenOfferedAmongTheFilters() = runTest {
        val site = SiteStub(::recordedSite)
        val source = source(site)

        val before = source.getFilterList()

        filterScope.coroutineContext.job.children.toList().forEach { it.join() }

        val after = source.getFilterList()
        val groups = after.filterIsInstance<TagGroup>().associate { it.name to it.state.size }

        assertEquals(FilterLabel.FETCH_HINT.key, before.last().name)
        assertTrue(before.none { it is TagGroup })
        assertEquals(listOf("/fictions/search?page=1"), site.paths)
        assertEquals(mapOf("genres" to 16, "tags" to 72, "content_warnings" to 7), groups)
    }

    @Test
    fun theSourceAsksTwoRequestsASecondOfItsHost() {
        val source = source(SiteStub(::recordedSite))
        val limiter = source.client.networkInterceptors.filterIsInstance<RateLimitInterceptor>().single()
        val window = limiter.ruleFor("https://www.royalroad.com/fictions/latest-updates".toHttpUrl())?.window

        assertEquals(Triple(2, 1.seconds, Duration.ZERO), window?.let { Triple(it.permits, it.period, it.interval) })
        assertNull(limiter.ruleFor("https://www.royalroadcdn.com/public/covers/1.webp".toHttpUrl()))
        assertEquals(listOf(RateLimit(2, 1.seconds)), source.hostBudgets)
        assertEquals(listOf("www.royalroad.com"), source.hosts)
    }

    @Test
    fun theRateLimitHoldsTheHostOfTheSiteAndSparesTheHostOfItsCovers() = LoopbackSite().use { site ->
        val filters = FilterDataCache(File(folder.root, "filters.json"), filterScope)
        val definition = ROYAL_ROAD.copy(baseUrl = site.address("www.royalroad.test"))
        val source = RoyalRoadSource(definition, site.client, filters)

        assertTrue(site.calls(3, source.client, "www.royalroad.test", "/fictions/latest-updates") >= 1.seconds)
        assertTrue(site.calls(3, source.client, "www.royalroadcdn.test", "/public/covers/1.webp") < 400.milliseconds)
    }

    @Test
    fun theSiteFileNamesThisClass() {
        val factory = SourceFactory(OkHttpClient(), folder.root, filterScope)

        assertTrue(factory.create(ROYAL_ROAD, themes = emptyList()) is RoyalRoadSource)
    }
}

/** The bounds of the search as the member typed them; a rating that is no number is left out. */
private val BOUNDS = mapOf("minPages" to "100", "maxPages" to " ", "minRating" to "4.5", "maxRating" to "five")
