package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.get
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import com.novelrealm.mobile.core.data.source.online.asJsoup
import com.novelrealm.mobile.core.data.source.theme.ChapterDateReader
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.data.source.theme.ThemeSettings
import com.novelrealm.mobile.core.data.source.theme.ThemeSource
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The parameter of the series page that orders it. */
private const val ORDER = "order"

/**
 * A site of the lightnovelwp WordPress theme, which keiyoushi has no code for: built in the shape of keiyoushi's
 * MangaThemesia, the same WordPress theme family, from what the pages of the theme show and the facts LNReader's
 * template of the theme reads. The series page lists and filters the novels, `/page/2/?s=...` searches them, the page
 * of a novel holds its details and every chapter, and `.epcontent` the text of a chapter. Open, with its hooks
 * protected and open as MangaThemesia's are, for the class of a site that changes some of them.
 */
open class LightNovelWp(themeSettings: ThemeSettings, network: OkHttpClient, filterCache: FilterDataCache) :
    ThemeSource<LightNovelWpSettings>(themeSettings, network, filterCache, LightNovelWpSettings.serializer()) {

    private val pages = LightNovelWpPages(settings, vocabulary)
    private val rows =
        LightNovelWpChapterRows(settings.chapters, ChapterDateReader(settings.chapters.date, vocabulary.relativeDates))
    private val seriesPage: HttpUrl by lazy {
        baseUrl.toHttpUrl().newBuilder().addPathSegment(settings.catalogue.seriesPath).addPathSegment("").build()
    }

    override val supportsFilterFetching: Boolean get() = settings.catalogue.fetchFilters

    override suspend fun getPopularNovel(page: Int): NovelsPage =
        listing(seriesPage.atPage(page).addQueryParameter(ORDER, settings.catalogue.popularOrder).build())

    override suspend fun getLatestUpdates(page: Int): NovelsPage =
        listing(seriesPage.atPage(page).addQueryParameter(ORDER, settings.catalogue.latestOrder).build())

    // The search of WordPress takes words alone; the filters apply to the series page.
    override suspend fun getSearchNovelList(page: Int, query: String, filters: FilterList): NovelsPage {
        val url = if (query.isBlank()) {
            seriesPage.atPage(page).addLightNovelWpFilters(filters).build()
        } else {
            baseUrl.toHttpUrl().newBuilder()
                .apply { if (page > 1) addPathSegments("page/$page/") }
                .addQueryParameter("s", query.trim())
                .build()
        }

        return listing(url)
    }

    // The page of a novel holds its details and its whole chapter list; a page without its series title, such as a
    // login wall answered with a 200, has none of them.
    override suspend fun getNovelUpdate(
        novel: SNovel,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SNovelUpdate {
        if (!fetchDetails && !fetchChapters) return SNovelUpdate(novel, chapters)

        val document = client.get(getNovelUrl(novel), headers).asJsoup()
        val title = pages.titleOf(document) ?: throw PageChangedException(document.location(), "series title")

        return SNovelUpdate(
            novel = if (fetchDetails) novelDetailsParse(document).copy(url = novel.url) else novel,
            chapters = if (fetchChapters) rows.parse(document, title, ::chapterFromElement) else chapters,
        )
    }

    override suspend fun fetchFilterData(): JsonElement =
        filterDataOf(client.get(seriesPage.atPage(1).build(), headers).asJsoup()).toJson()

    override fun getFilterList(data: JsonElement?): FilterList = lightNovelWpFilters(filterOptions, filterData(data))

    // A chapter page links to its series, which keiyoushi's MangaThemesia follows; another page of the site, such as
    // a post, has no series title and opens nothing.
    override suspend fun novelPageAt(url: HttpUrl): Document? {
        val page = client.get(url.newBuilder().query(null).fragment(null).build(), headers).asJsoup()
        val series = page.selectFirst(settings.details.seriesLink)?.absUrl("href")?.toHttpUrlOrNull()
        val document = series?.let { client.get(it, headers).asJsoup() } ?: page

        return document.takeIf { pages.titleOf(it) != null }
    }

    override fun novelDetailsParse(document: Document): SNovel =
        pages.details(document, document.location().toHttpUrl().encodedPath)

    /** The novels of [document], a listing or a search page, keiyoushi's `searchMangaParse`. */
    protected open fun novelsPageParse(document: Document): NovelsPage = pages.listing(document)

    /** The chapter of [element], a row of the list of the novel [novelTitle], keiyoushi's `chapterFromElement`. */
    protected open fun chapterFromElement(element: Element, novelTitle: String): SChapter? =
        rows.chapterOf(element, novelTitle)

    private suspend fun listing(url: HttpUrl): NovelsPage = novelsPageParse(client.get(url, headers).asJsoup())
}

/** This listing at [page], `?page=2`. */
private fun HttpUrl.atPage(page: Int): HttpUrl.Builder =
    newBuilder().apply { if (page > 1) addQueryParameter("page", page.toString()) }
