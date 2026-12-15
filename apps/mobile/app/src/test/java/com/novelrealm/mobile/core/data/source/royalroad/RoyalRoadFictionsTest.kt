package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val LOCKED_CHAPTER = "$FICTION/chapter/9001014"
private const val OPEN_CHAPTER = "$FICTION/chapter/9001012"
private const val SHORT_LINK = "/fiction/chapter/9001011"

/** The pages of the site at their paths, read by [RoyalRoadFictions] at the time [now] gives, and the paths it read. */
private class Pages(private val html: (String) -> String = { recorded("royalroad/fiction.html") }) {

    var now = 0L

    val read = mutableListOf<String>()

    fun fictions() = RoyalRoadFictions(::fetch, clock = { now })

    fun fetch(path: String): Document {
        read += path

        return Jsoup.parse(html(path), "https://www.royalroad.com$path")
    }
}

/**
 * The redirects of the site, which OkHttp follows: a request for one of [locations] goes on to the address it names,
 * and the answer carries that address, as after a 302.
 */
private class Redirects(private val locations: Map<String, String>) : Interceptor {

    val redirected = CopyOnWriteArrayList<String>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val location = locations[request.url.encodedPath] ?: return chain.proceed(request)

        redirected += request.url.encodedPath

        return chain.proceed(request.newBuilder().url(request.url.newBuilder().encodedPath(location).build()).build())
    }
}

class RoyalRoadFictionsTest {

    @Test
    fun aPageReadInTheLastSecondsAnswersTheCallsAfterItAndAnOlderOneIsReadAgain() = runTest {
        val pages = Pages()
        val fictions = pages.fictions()

        fictions.page(FICTION)
        pages.now = 9.seconds.inWholeMilliseconds
        fictions.page(FICTION)
        pages.now = 10.seconds.inWholeMilliseconds
        fictions.page(FICTION)

        assertEquals(listOf(FICTION, FICTION_PAGE), pages.read)
    }

    @Test
    fun callsForThePageBeingReadWaitForItRatherThanAskingTheSiteAgain() = runTest {
        val answered = CompletableDeferred<Unit>()
        val pages = Pages()
        val fictions = RoyalRoadFictions(
            fetch = { path ->
                answered.await()
                pages.fetch(path)
            },
            clock = { 0L },
        )

        val calls = List(3) { async { fictions.page(FICTION) } }

        runCurrent()
        answered.complete(Unit)

        assertEquals(1, calls.awaitAll().distinct().size)
        assertEquals(listOf(FICTION), pages.read)
    }

    @Test
    fun anOpenChapterOfAListKeptForMinutesNeedsNoListButALockedOneOrAnOlderListReadsItAgain() = runTest {
        val pages = Pages()
        val fictions = pages.fictions()

        fictions.page(FICTION)
        pages.now = 14.minutes.inWholeMilliseconds

        val open = fictions.listed(SChapter(OPEN_CHAPTER, ""))
        val locked = fictions.listed(SChapter(LOCKED_CHAPTER, ""))

        pages.now = 30.minutes.inWholeMilliseconds
        fictions.listed(SChapter(OPEN_CHAPTER, ""))

        assertEquals(CHECKED_CHAPTER_PAGE, open?.pageAddress)
        assertTrue(locked?.isLocked == true)
        assertEquals(listOf(FICTION, FICTION_PAGE, FICTION_PAGE), pages.read)
    }

    @Test
    fun aListTheSiteChangedGivesNoChapterSoThatItIsReadAtItsAddressAndTheDetailsStillRead() = runTest {
        val changed = recorded("royalroad/fiction.html").replace("window.chapters", "window.parts")
        val fictions = Pages { changed }.fictions()

        val listed = fictions.listed(SChapter(OPEN_CHAPTER, ""))
        val page = fictions.page(FICTION)

        assertNull(listed)
        assertTrue(page.chapters.exceptionOrNull() is PageChangedException)
        assertEquals("The Copper Lantern", page.details.getOrNull()?.title)
    }

    @Test
    fun theShortLinkOfAChapterWhosePageNamesNoFictionIsAPageTheSiteChanged() = runTest {
        val fictions = Pages { """<div class="chapter-inner chapter-content"><p>Text</p></div>""" }.fictions()

        val failure = runCatching { fictions.fictionOfChapter(SHORT_LINK) }.exceptionOrNull()

        assertEquals("fiction of the chapter", (failure as? PageChangedException)?.what)
    }

    @get:Rule
    val folder = TemporaryFolder()

    private val filterScope = CoroutineScope(Job())

    private fun source(client: OkHttpClient) =
        RoyalRoadSource(ROYAL_ROAD, client, FilterDataCache(File(folder.root, "royalroad.json"), filterScope))

    @Test
    fun theDetailsThenTheChaptersOfAFictionComeFromOnePageAtItsFullAddress() = runTest {
        val site = SiteStub(::recordedSite)
        val source = source(site.client)
        val card = source.getPopularNovel(2).novels.first()

        source.getNovelDetails(card)
        source.getChapterList(card)

        assertEquals(listOf(FICTION_PAGE), site.paths.drop(1))
    }

    @Test
    fun aFictionSeenOnACardIsAskedAtItsFullAddressWithoutTheRedirect() = runTest {
        val site = SiteStub(::recordedSite)
        val source = source(site.client)

        source.getPopularNovel(2)
        source.getNovelUpdate(SNovel(FICTION, "Kept title"), emptyList(), fetchDetails = true, fetchChapters = true)

        assertEquals(listOf(FICTION_PAGE), site.paths.drop(1))
    }

    @Test
    fun aChapterTheListOfItsFictionLocksIsLockedWithoutReadingItsPage() = runTest {
        val site = SiteStub(::recordedSite)

        val failure = runCatching { source(site.client).getChapterText(SChapter(LOCKED_CHAPTER, "")) }.exceptionOrNull()

        assertEquals("https://www.royalroad.com$LOCKED_CHAPTER", (failure as? ChapterTextException.Locked)?.url)
        assertEquals(listOf(FICTION), site.paths)
    }

    @Test
    fun anOpenChapterIsReadAtTheAddressItsListGivesAndTheListServesTheNextChapter() = runTest {
        val site = SiteStub(::recordedSite)
        val source = source(site.client)

        source.getChapterText(SChapter(FIRST_CHAPTER, ""))
        runCatching { source.getChapterText(SChapter("$FICTION/chapter/9001012", "")) }

        assertEquals(listOf(FICTION, FIRST_CHAPTER_PAGE, CHECKED_CHAPTER_PAGE), site.paths)
    }

    @Test
    fun aChapterOfAFewWordsIsReadAsItsText() = runTest {
        val notice = "Hiatus until March: the author is moving house."
        val short = """<div class="chapter-inner chapter-content"><p>$notice</p></div>"""
        val site = SiteStub { request ->
            if (request.url.encodedPath in setOf(FIRST_CHAPTER, FIRST_CHAPTER_PAGE)) SiteAnswer(short)
            else recordedSite(request)
        }

        assertEquals(notice, source(site.client).getChapterText(SChapter(FIRST_CHAPTER, "")))
    }

    @Test
    fun theShortLinkOfAChapterOpensItsFiction() = runTest {
        val site = SiteStub(::recordedSite)

        val page = source(site.client).getSearchNovel(1, "https://www.royalroad.com$SHORT_LINK", FilterList())

        assertEquals(listOf(FICTION), page.novels.map { it.url })
        assertEquals("The Copper Lantern", page.novels.single().title)
        assertEquals(listOf(SHORT_LINK, FICTION_PAGE), site.paths)
    }

    @Test
    fun theShortLinkOfAChapterRedirectedToItsChapterOpensItsFictionWithoutTheCanonicalLink() = runTest {
        val redirects = Redirects(mapOf(SHORT_LINK to FIRST_CHAPTER_PAGE))
        val withoutCanonical = recorded("royalroad/chapter.html").replace(Regex("""<link rel="canonical"[^>]*>"""), "")
        val site = SiteStub { request ->
            if (request.url.encodedPath == FIRST_CHAPTER_PAGE) SiteAnswer(withoutCanonical) else recordedSite(request)
        }

        val client = OkHttpClient.Builder().addInterceptor(redirects).addInterceptor(site).build()
        val page = source(client).getSearchNovel(1, "https://www.royalroad.com$SHORT_LINK", FilterList())

        assertEquals(listOf(FICTION), page.novels.map { it.url })
        assertEquals(listOf(SHORT_LINK), redirects.redirected)
        assertEquals(listOf(FIRST_CHAPTER_PAGE, FICTION_PAGE), site.paths)
    }
}
