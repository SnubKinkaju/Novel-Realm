package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOVEL = "/plain-novel.html"

private val PLAIN = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "plainnovels",
    name = "Plain Novels",
    language = "en",
    baseUrl = "https://plainnovels.example",
    kotlin = "PlainNovels",
)

private const val SHEET = """
    <div class="col-info-desc"><h3 class="title">Plain Novel</h3><div id="rating" data-novel-id="4242"></div>
    <ul class="info info-meta"><li><h3>Status:</h3><a href="/status/ongoing">Ongoing</a></li></ul></div>
"""

private const val ARCHIVE = """
    <ul class="list-chapter">
      <li><a href="/plain-novel/chapter-1.html" title="Chapter 1">Chapter 1</a></li>
      <li><a href="/plain-novel/chapter-2.html" title="Chapter 2">Chapter 2</a></li>
    </ul>
"""

/** A chapter of the template's older pages, its text in `.txt`, an advertisement among its paragraphs. */
private val CHAPTER_PAGE = """
    <div class="txt"><p>${"The ferry left late, its lamps swinging over the dark water. ".repeat(4)}</p>
    <ins class="adsbygoogle">Advertisement</ins><p>The bridge creaked under the cart, but it held.</p></div>
"""

/** An archive whose links hold a notice of the translator beside the chapters. */
private const val ANNOUNCING_ARCHIVE = """
    <ul class="list-chapter">
      <li><a href="/plain-novel/chapter-1.html" title="Chapter 1">Chapter 1</a></li>
      <li><a class="notice" href="/plain-novel/hiatus.html" title="Notice">Notice</a></li>
      <li><a href="/plain-novel/chapter-2.html" title="Chapter 2">Chapter 2</a></li>
    </ul>
"""

/** A site of the template whose addresses do not hold the id of a novel, as most of them. */
private open class PlainNovels(network: OkHttpClient, filterCache: FilterDataCache) :
    ReadNovelFull(PLAIN, network, filterCache) {

    override val popularPath: String = "/most-popular"

    override val latestPath: String = "/latest-release"

    override fun searchUrl(page: Int, query: String, filters: FilterList): HttpUrl =
        "$baseUrl/search".toHttpUrl().newBuilder().addQueryParameter("keyword", query).build().atPage(page)

    override fun novelPathOf(url: HttpUrl): String? = url.encodedPath.takeIf { it.endsWith(".html") }
}

/** A site of the template whose class leaves the notices of its archive out, through the hook of a chapter alone. */
private class AnnouncingNovels(network: OkHttpClient, filterCache: FilterDataCache) :
    PlainNovels(network, filterCache) {

    override fun chapterFromElement(element: Element, novelTitle: String): SChapter? =
        if (element.hasClass("notice")) null else super.chapterFromElement(element, novelTitle)
}

private fun plainSite(request: Request): SiteAnswer? = when (request.url.encodedPath) {
    NOVEL -> SiteAnswer(SHEET)
    "/ajax/chapter-archive" -> SiteAnswer(ARCHIVE)
    "/plain-novel/chapter-1.html" -> SiteAnswer(CHAPTER_PAGE)
    else -> null
}

class ReadNovelFullTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun source(site: SiteStub) =
        PlainNovels(site.client, FilterDataCache(File(folder.root, "plain.json"), CoroutineScope(Job())))

    @Test
    fun theListingsAndTheSearchArePagedByAParameter() = runTest {
        val site = SiteStub { SiteAnswer("<html></html>") }
        val source = source(site)

        source.getPopularNovel(1)
        source.getLatestUpdates(3)
        source.getSearchNovel(2, "tide", FilterList())

        assertEquals(listOf("/most-popular", "/latest-release?page=3", "/search?keyword=tide&page=2"), site.paths)
    }

    @Test
    fun theChapterListReadsTheIdOfTheNovelFromItsPageWhenItsAddressHasNone() = runTest {
        val site = SiteStub(::plainSite)

        val chapters = source(site).getChapterList(SNovel(url = NOVEL, title = ""))

        assertEquals(listOf(NOVEL, "/ajax/chapter-archive?novelId=4242"), site.paths)
        assertEquals(listOf("/plain-novel/chapter-2.html", "/plain-novel/chapter-1.html"), chapters.map { it.url })
    }

    @Test
    fun theDetailsAndTheChaptersAtOnceReadThePageOfTheNovelOnce() = runTest {
        val site = SiteStub(::plainSite)
        val novel = SNovel(url = NOVEL, title = "")

        val update = source(site).getNovelUpdate(novel, emptyList(), fetchDetails = true, fetchChapters = true)

        assertEquals(SNovel.Status.ONGOING, update.novel().status)
        assertEquals(2, update.chapters().size)
        assertEquals(listOf(NOVEL, "/ajax/chapter-archive?novelId=4242"), site.paths)
    }

    @Test
    fun aPageOfANovelWithoutItsIdIsAPageTheSourceNoLongerReads() = runTest {
        val site = SiteStub { SiteAnswer("""<h3 class="title">Plain Novel</h3>""") }

        val failure = runCatching { source(site).getChapterList(SNovel(url = NOVEL, title = "")) }

        assertEquals("novel id", (failure.exceptionOrNull() as? PageChangedException)?.what)
    }

    @Test
    fun theTextOfTheTemplateIsReadWithoutItsAdvertisements() = runTest {
        val site = SiteStub(::plainSite)

        val text = source(site).getChapterText(SChapter(url = "/plain-novel/chapter-1.html", name = ""))

        assertEquals(2, text.lines().size)
        assertTrue(text.endsWith("The bridge creaked under the cart, but it held."))
    }

    @Test
    fun theClassOfASiteChangesTheHookOfAChapterAndKeepsTheRestOfTheTemplate() = runTest {
        val site = SiteStub { request ->
            val archive = request.url.encodedPath == "/ajax/chapter-archive"

            if (archive) SiteAnswer(ANNOUNCING_ARCHIVE) else plainSite(request)
        }

        val cache = FilterDataCache(File(folder.root, "plain.json"), CoroutineScope(Job()))
        val source = AnnouncingNovels(site.client, cache)

        val chapters = source.getChapterList(SNovel(url = NOVEL, title = "Plain Novel"))

        assertEquals(listOf("Chapter 2", "Chapter 1"), chapters.map { it.name })
        assertEquals(listOf(2f, 1f), chapters.map { it.chapterNumber })
    }

    @Test
    fun anAddressOfTheSiteOpensItsNovel() = runTest {
        val site = SiteStub(::plainSite)

        val page = source(site).getSearchNovel(1, "https://plainnovels.example$NOVEL", FilterList())

        assertEquals("Plain Novel", page.novels.single().title)
    }
}
