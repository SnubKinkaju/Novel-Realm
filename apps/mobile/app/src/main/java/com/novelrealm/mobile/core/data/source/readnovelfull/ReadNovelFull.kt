package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private const val PAGE = "page"

/**
 * A site of the readnovelfull template, which keiyoushi has no code for, written from what its pages show and in the
 * shape of keiyoushi's multisrc themes: listings of `.list-novel` rows paged by `?page=`, and what [ReadNovelFullBase]
 * reads of a novel and its chapters. A site of the template gives its listings, its search and the address of its
 * novels, and overrides the protected hooks its pages need, as the class of a site of a theme does.
 */
abstract class ReadNovelFull(site: SiteDefinition, network: OkHttpClient, filterCache: FilterDataCache) :
    ReadNovelFullBase(site, network, filterCache) {

    /** The listing of the most read novels. */
    protected abstract val popularPath: String

    /** The listing of the novels updated last. */
    protected abstract val latestPath: String

    /** The address of the page [page] of a search for [query] with [filters]. */
    protected abstract fun searchUrl(page: Int, query: String, filters: FilterList): HttpUrl

    override suspend fun getPopularNovel(page: Int): NovelsPage =
        listing((baseUrl + popularPath).toHttpUrl().atPage(page))

    override suspend fun getLatestUpdates(page: Int): NovelsPage =
        listing((baseUrl + latestPath).toHttpUrl().atPage(page))

    override suspend fun getSearchNovelList(page: Int, query: String, filters: FilterList): NovelsPage =
        listing(searchUrl(page, query, filters))

    /** The novels of [document], a listing or a search page, keiyoushi's `searchMangaParse`. */
    protected open fun novelsPageParse(document: Document): NovelsPage = pages.listing(document, ::novelFromElement)

    /** The novel of [element], a row of a listing, keiyoushi's `searchMangaFromElement`. */
    protected open fun novelFromElement(element: Element): SNovel? = pages.card(element)

    private suspend fun listing(url: HttpUrl): NovelsPage = novelsPageParse(client.page(url, headers))
}

/** This address at [page], `?page=2`; the first page has no parameter, as in the site's own links. */
internal fun HttpUrl.atPage(page: Int): HttpUrl =
    if (page > 1) newBuilder().addQueryParameter(PAGE, page.toString()).build() else this
