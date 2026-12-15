package com.novelrealm.mobile.core.data.source.online

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.getRequest
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.urlWithoutDomain
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LISTING = """
<div class="novel"><a href="https://example.org/novel/river/">A River</a></div>
<div class="novel"><a href="/novel/hill/">A Hill</a></div>
<a class="next" href="?page=2">Next</a>
"""

private const val NOVEL_PAGE = """
<h1>A River</h1><span class="author">Someone</span>
<ul><li><a href="/novel/river/2/">Chapter 2</a></li><li><a href="/novel/river/1/">Chapter 1</a></li></ul>
"""

private const val CHAPTER_PAGE = """<div class="text"><p>First paragraph.</p><p>Second paragraph.</p></div>"""

/** A site of plain HTML pages: a listing, the page of a novel with its chapters, and the page of a chapter. */
private class PagesSource(network: OkHttpClient) : ParsedHttpSource(network) {
    override val name = "Pages"
    override val lang = "en"
    override val baseUrl = "https://example.org"
    override val supportsLatest = true

    override fun popularNovelRequest(page: Int): Request = getRequest("$baseUrl/popular/?page=$page", headers)

    override fun latestUpdatesRequest(page: Int): Request = getRequest("$baseUrl/latest/?page=$page", headers)

    override fun searchNovelRequest(page: Int, query: String, filters: FilterList): Request =
        getRequest("$baseUrl/?s=$query", headers)

    override fun popularNovelSelector() = "div.novel"

    override fun popularNovelFromElement(element: Element) = element.selectFirst("a").let { link ->
        SNovel(url = urlWithoutDomain(link?.absUrl("href").orEmpty()), title = link?.text().orEmpty())
    }

    override fun popularNovelNextPageSelector() = "a.next"

    override fun latestUpdatesSelector() = popularNovelSelector()

    override fun latestUpdatesFromElement(element: Element) = popularNovelFromElement(element)

    override fun latestUpdatesNextPageSelector(): String? = null

    override fun searchNovelSelector() = popularNovelSelector()

    override fun searchNovelFromElement(element: Element) = popularNovelFromElement(element)

    override fun searchNovelNextPageSelector() = popularNovelNextPageSelector()

    override fun novelDetailsParse(document: Document) =
        SNovel(url = "", title = document.selectText("h1").orEmpty(), author = document.selectText(".author"))
    override fun chapterListSelector() = "li a"

    override fun chapterFromElement(element: Element) =
        SChapter(url = urlWithoutDomain(element.absUrl("href")), name = element.text())
    override fun chapterTextParse(document: Document) = document.select("div.text p").joinToString("\n") { it.text() }
}

private val site = SiteStub { request ->
    when (request.url.encodedPath) {
        "/popular/", "/latest/" -> SiteAnswer(LISTING)
        "/novel/river/" -> SiteAnswer(NOVEL_PAGE)
        "/novel/river/1/" -> SiteAnswer(CHAPTER_PAGE)
        else -> null
    }
}

class ParsedHttpSourceTest {

    private val source = PagesSource(site.client)

    @Test
    fun aListingReadsItsNovelsAndWhetherAPageFollows() = runTest {
        val popular = source.getPopularNovel(1)
        val latest = source.getLatestUpdates(1)

        assertEquals(listOf("/novel/river/", "/novel/hill/"), popular.novels.map { it.url })
        assertEquals(listOf("A River", "A Hill"), popular.novels.map { it.title })
        assertTrue(popular.hasNextPage)
        assertFalse(latest.hasNextPage)
    }

    @Test
    fun theDetailsKeepTheAddressTheNovelWasListedAt() = runTest {
        val novel = source.getNovelDetails(SNovel(url = "/novel/river/", title = "Listed"))

        assertEquals("/novel/river/", novel.url)
        assertEquals("A River", novel.title)
        assertEquals("Someone", novel.author)
        assertTrue(novel.initialized)
    }

    @Test
    fun theChaptersAndTheirTextComeFromTheirPages() = runTest {
        val chapters = source.getChapterList(SNovel(url = "/novel/river/", title = "A River"))
        val text = source.getChapterText(chapters.last())

        assertEquals(listOf("/novel/river/2/", "/novel/river/1/"), chapters.map { it.url })
        assertEquals("First paragraph.\nSecond paragraph.", text)
        assertEquals("https://example.org/novel/river/1/", source.getChapterUrl(chapters.last()))
    }
}
