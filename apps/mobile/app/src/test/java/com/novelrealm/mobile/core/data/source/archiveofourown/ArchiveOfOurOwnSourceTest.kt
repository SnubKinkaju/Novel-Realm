package com.novelrealm.mobile.core.data.source.archiveofourown

import com.novelrealm.mobile.core.data.source.LoopbackSite
import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.definition.ContentRating
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import java.io.File
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val BASE_URL = "https://archiveofourown.org"
private const val WORK = "/works/7000001"
private const val ONE_SHOT = "/works/7000029"
private const val SECOND_CHAPTER = "$WORK/chapters/7000003"

/** The site file of archiveofourown.org in [language], its address [baseUrl] in place of the site's for a local one. */
internal fun archiveOfOurOwn(language: String = "en", key: String = "archiveofourown", baseUrl: String = BASE_URL) =
    SiteDefinition(
        schema = 1,
        revision = 1,
        minAppEngine = 1,
        key = key,
        name = "Archive of Our Own",
        language = language,
        baseUrl = baseUrl,
        kotlin = "ArchiveOfOurOwn",
        contentRating = ContentRating.MIXED,
    )

private val ENGLISH = archiveOfOurOwn()
private val FRENCH = archiveOfOurOwn("fr", "archiveofourown-fr")

/**
 * archiveofourown.org as recorded under src/test/resources/extensions/archiveofourown, its texts synthetic. The page of
 * a work of several chapters is that of its first chapter, where the site redirects.
 */
private fun recordedSite(request: Request): SiteAnswer? = when (request.url.encodedPath) {
    "/works/search" -> SiteAnswer(recorded("archiveofourown/search.html"))
    WORK -> SiteAnswer(recorded("archiveofourown/work.html"))
    "$WORK/navigate" -> SiteAnswer(recorded("archiveofourown/navigate.html"))
    SECOND_CHAPTER, "/chapters/7000003" -> SiteAnswer(recorded("archiveofourown/chapter.html"))
    ONE_SHOT -> SiteAnswer(recorded("archiveofourown/oneshot.html"))
    "$ONE_SHOT/navigate" -> SiteAnswer(recorded("archiveofourown/oneshot-navigate.html"))
    else -> null
}

private fun Request.parameters(): List<Pair<String, String?>> =
    (0 until url.querySize).map { url.queryParameterName(it) to url.queryParameterValue(it) }

class ArchiveOfOurOwnSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun source(site: SiteStub, definition: SiteDefinition = ENGLISH) = ArchiveOfOurOwnSource(
        definition,
        site.client,
        FilterDataCache(File(folder.root, "${definition.key}.json"), CoroutineScope(Job())),
    )

    @Test
    fun thePopularWorksAreThoseOfTheLanguageOfTheSiteWithTheMostKudos() = runTest {
        val site = SiteStub(::recordedSite)

        val page = source(site, FRENCH).getPopularNovel(2)

        assertEquals(
            listOf(
                "commit" to "Search",
                "page" to "2",
                "work_search[language_id]" to "fr",
                "work_search[sort_column]" to "kudos_count",
                "work_search[sort_direction]" to "desc",
            ),
            site.requests.single().parameters(),
        )

        assertEquals(listOf("/works/7000034", "/works/7000035", "/works/7000038"), page.novels.map { it.url })
        assertEquals(listOf("Synthetic Work 1", "Synthetic Work 2", "Synthetic Work 3"), page.novels.map { it.title })
        assertEquals(listOf("writer1", "writer1", "writer2"), page.novels.map { it.author })
        assertTrue(page.hasNextPage)
    }

    @Test
    fun aWorkOfTheSearchCarriesItsStatusItsSummaryAndItsTagsButNoCover() = runTest {
        val works = source(SiteStub(::recordedSite)).getPopularNovel(1).novels

        assertEquals(
            listOf(SNovel.Status.COMPLETED, SNovel.Status.ONGOING, SNovel.Status.ONGOING),
            works.map { it.status },
        )

        assertEquals(3, works[1].description?.split("\n\n")?.size)
        assertEquals("Fandom 1", works.first().genres.first())
        assertTrue("Underage Sex" in works.first().genres)
        assertTrue(works.all { it.thumbnailUrl == null && !it.initialized })
    }

    @Test
    fun theLatestWorksAreTheLastUpdated() = runTest {
        val site = SiteStub(::recordedSite)

        source(site).getLatestUpdates(1)

        val parameters = site.requests.single().parameters()

        assertEquals("/works/search", site.requests.single().url.encodedPath)
        assertTrue("work_search[language_id]" to "en" in parameters)
        assertTrue("work_search[sort_column]" to "revised_at" in parameters)
    }

    @Test
    fun theLastPageOfTheSearchHasNoNextPage() = runTest {
        val last = recorded("archiveofourown/search.html").replace("rel=\"next\"", "")

        assertFalse(source(SiteStub { SiteAnswer(last) }).getPopularNovel(4312).hasNextPage)
    }

    @Test
    fun aSearchByWordsComesByRelevance() = runTest {
        val site = SiteStub(::recordedSite)

        source(site).getSearchNovel(1, " coffee shop ", FilterList())

        val parameters = site.requests.single().parameters()

        assertTrue("work_search[query]" to "coffee shop" in parameters)
        assertTrue("work_search[sort_column]" to "_score" in parameters)
    }

    @Test
    fun theDetailsNameTheAuthorOfTheWorkAndEveryTagFandomsFirst() = runTest {
        val site = SiteStub(::recordedSite)

        val work = source(site).getNovelDetails(SNovel(url = WORK, title = "Listed title"))

        assertEquals(listOf("$WORK?view_adult=true"), site.paths)
        assertEquals(WORK, work.url)
        assertEquals("Synthetic Work 1", work.title)
        assertEquals("writer1", work.author)
        assertEquals(SNovel.Status.COMPLETED, work.status)
        assertEquals(4, work.description?.split("\n\n")?.size)
        assertEquals(
            listOf("Fandom 1", "Teen And Up Audiences", "No Archive Warnings Apply", "M/M", "Character 1/Character 2"),
            work.genres.take(5),
        )

        assertEquals(33, work.genres.size)
        assertNull(work.thumbnailUrl)
        assertTrue(work.altTitles.isEmpty() && work.initialized)
    }

    @Test
    fun aWorkWithEveryChapterItsAuthorPlannedIsComplete() = runTest {
        val site = SiteStub(::recordedSite)
        val inProgress = recorded("archiveofourown/work.html").replace(">6/6<", ">6/?<")
        val unfinished = SiteStub { SiteAnswer(inProgress) }

        val oneShot = source(site).getNovelDetails(SNovel(url = ONE_SHOT, title = ""))
        val ongoing = source(unfinished).getNovelDetails(SNovel(url = WORK, title = ""))

        assertEquals(SNovel.Status.COMPLETED, oneShot.status)
        assertEquals("writer2", oneShot.author)
        assertEquals(SNovel.Status.ONGOING, ongoing.status)
    }

    @Test
    fun theChaptersComeFromTheChapterIndexNewestFirst() = runTest {
        val site = SiteStub(::recordedSite)

        val chapters = source(site).getChapterList(SNovel(url = WORK, title = ""))

        val newest = SChapter("$WORK/chapters/7000007", "6. Chapter 6", 6f, dateUpload = epochDay("2024-04-08"))
        val first = SChapter("$WORK/chapters/7000002", "1. Chapter 1", 1f, dateUpload = epochDay("2024-03-04"))

        assertEquals(listOf("$WORK/navigate?view_adult=true"), site.paths)
        assertEquals(6, chapters.size)
        assertEquals(newest, chapters.first())
        assertEquals(first, chapters.last())
    }

    @Test
    fun aOneShotHasTheOneChapterOfItsIndex() = runTest {
        val chapters = source(SiteStub(::recordedSite)).getChapterList(SNovel(url = ONE_SHOT, title = ""))

        assertEquals(listOf("$ONE_SHOT/chapters/7000033"), chapters.map { it.url })
    }

    @Test
    fun anIndexWithoutARowGivesTheWorkAsItsOneChapter() = runTest {
        val rows = Regex("""<li><a href="/works/7000001/chapters.*""")
        val empty = recorded("archiveofourown/navigate.html").replace(rows, "")

        val chapters = source(SiteStub { SiteAnswer(empty) }).getChapterList(SNovel(url = WORK, title = ""))

        assertEquals(listOf(SChapter(url = WORK, name = "Synthetic Work 1", chapterNumber = 1f)), chapters)
    }

    @Test
    fun theTextOfAChapterIsItsParagraphsWithoutItsNotesOrTheHeadingOfTheSite() = runTest {
        val site = SiteStub(::recordedSite)

        val text = source(site).getChapterText(SChapter(url = SECOND_CHAPTER, name = "2. Chapter 2"))

        assertEquals(listOf("$SECOND_CHAPTER?view_adult=true"), site.paths)
        assertEquals(11, text.lines().size)
        assertTrue(text.startsWith("The lantern swung above the quay"))
        assertFalse("Chapter Text" in text || "Synthetic text" in text)
    }

    // A skin hides one version of a message for the width of the screen, or a translation until hovered: the reader
    // applies no skin, so it keeps every version, and the underlined text the site allows.
    @Test
    fun theTextAWorkSkinHidesStaysInTheChapter() = runTest {
        val skin = """
            #workskin .mobile-only { display: none; }
            @media (max-width: 42em) { #workskin .desktop-only { display: none; } }
            #workskin .tooltip .trans { visibility: hidden; }
            #workskin .tooltip:hover .trans { visibility: visible; }
        """.trimIndent()
        val text = """<p class="mobile-only">Seen on a phone.</p><p class="desktop-only">Seen on a desktop.</p>""" +
            """<p><span class="tooltip">Bonjour <span class="trans">(Hello)</span></span> and <ins>this</ins>.</p>"""
        val heading = """id="work">Chapter Text</h3>"""
        val page = recorded("archiveofourown/chapter.html").replaceFirst("</style>", "$skin</style>")
            .replace(heading, heading + text)

        val chapter = source(SiteStub { SiteAnswer(page) }).getChapterText(SChapter(url = SECOND_CHAPTER, name = ""))

        assertEquals(
            listOf("Seen on a phone.", "Seen on a desktop.", "Bonjour (Hello) and this."),
            chapter.lines().take(3),
        )
    }

    @Test
    fun aOneShotReadFromThePageOfItsWorkIsItsText() = runTest {
        val text = source(SiteStub(::recordedSite)).getChapterText(SChapter(url = ONE_SHOT, name = ""))

        assertEquals(7, text.lines().size)
        assertFalse("Work Text" in text)
    }

    @Test
    fun anAddressOfTheSiteOpensItsWorkWhateverItsHostOrCollection() = runTest {
        val site = SiteStub(::recordedSite)
        val source = source(site)
        val shared = listOf(
            "$BASE_URL$SECOND_CHAPTER",
            "https://www.archiveofourown.org$WORK",
            "https://ao3.org$SECOND_CHAPTER",
            "$BASE_URL/collections/exchange2025$WORK",
        )

        val opened = shared.map { source.getSearchNovel(1, it, FilterList()).novels.map(SNovel::url) }
        val elsewhere = source.getSearchNovel(1, "https://example.org$WORK", FilterList())

        assertEquals(List(shared.size) { listOf(WORK) }, opened)
        assertTrue(elsewhere.novels.isEmpty())
        assertEquals(List(shared.size) { "$BASE_URL$WORK?view_adult=true" }, site.requests.map { it.url.toString() })
    }

    // The site shows a chapter at /chapters/<id> in place: its page links to its work.
    @Test
    fun theShortAddressOfAChapterOpensItsWork() = runTest {
        val site = SiteStub(::recordedSite)

        val opened = source(site).getSearchNovel(1, "$BASE_URL/chapters/7000003", FilterList())

        assertEquals(listOf(WORK), opened.novels.map { it.url })
        assertEquals(listOf("/chapters/7000003?view_adult=true", "$WORK?view_adult=true"), site.paths)
    }

    @Test
    fun theRateLimitHoldsTheHostsOfTheSiteAndSparesAnyOtherHost() = LoopbackSite().use { site ->
        val filters = FilterDataCache(File(folder.root, "filters.json"), CoroutineScope(Job()))
        val definition = archiveOfOurOwn(baseUrl = site.address("archiveofourown.test"))
        val source = ArchiveOfOurOwnSource(definition, site.client, filters)

        assertTrue(site.twoCalls(source.client, "archiveofourown.test", "/works") >= 2.seconds)
        assertTrue(site.twoCalls(source.client, "images.example.test", "/drawing.png") < 400.milliseconds)
    }
}

private fun epochDay(date: String): Long = Instant.parse("${date}T00:00:00Z").toEpochMilli()
