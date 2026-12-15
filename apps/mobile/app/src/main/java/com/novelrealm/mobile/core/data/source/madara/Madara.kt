// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/Madara.kt.
// Modified for Novel Realm: the template, the page size and the type of the works kept read from the theme and site
// files, `text` for the novels; the search by the alternative titles optional; the novels of both searches merged by
// their path. Left out: the related novels.
package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.post
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.asJsoup
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.data.source.theme.ThemeSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonElement
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** What a page of `madara_load_more` lists. */
private enum class BrowseMode { POPULAR, LATEST, SEARCH }

/** A search of `madara_load_more`: its words and filters, and whether the words are alternative titles. */
private data class AjaxSearch(val query: String, val filters: FilterList, val byAltTitle: Boolean = false)

private val NO_SEARCH = AjaxSearch("", FilterList())

/**
 * A site of Madara whose catalogue comes from `admin-ajax.php` with `action=madara_load_more`, the theme's own
 * infinite scroll: one request a page, the filters in the query of WP Manga. Open, as keiyoushi's Madara is, for the
 * class of a site that changes some of its hooks.
 */
open class Madara(themeSettings: ThemeSettings, network: OkHttpClient, filterCache: FilterDataCache) :
    MadaraBase(themeSettings, network, filterCache) {

    override suspend fun getPopularNovel(page: Int): NovelsPage = ajaxList(page, BrowseMode.POPULAR, NO_SEARCH)

    override suspend fun getLatestUpdates(page: Int): NovelsPage = ajaxList(page, BrowseMode.LATEST, NO_SEARCH)

    // WordPress searches the titles alone, and WP Manga keeps the alternative ones in a meta of the post.
    override suspend fun getSearchNovelList(page: Int, query: String, filters: FilterList): NovelsPage {
        val search = AjaxSearch(query, filters)

        if (query.isBlank() || !settings.catalogue.searchByAltTitles) {
            return ajaxList(page, BrowseMode.SEARCH, search)
        }

        val pages = coroutineScope {
            awaitAll(
                async { ajaxList(page, BrowseMode.SEARCH, search) },
                async { ajaxList(page, BrowseMode.SEARCH, search.copy(byAltTitle = true)) },
            )
        }

        return NovelsPage(pages.flatMap(NovelsPage::novels).distinctBy(SNovel::url), pages.any(NovelsPage::hasNextPage))
    }

    override fun getHomeUrl(): String = "$baseUrl/${settings.site.contentPath}/?m_orderby=views"

    override fun getFilterList(data: JsonElement?): FilterList =
        if (settings.catalogue.filters.enabled) madaraFilters(filterOptions, siteGenres(data)) else FilterList()

    private suspend fun ajaxList(page: Int, mode: BrowseMode, search: AjaxSearch): NovelsPage {
        val catalogue = settings.catalogue
        val chapterType = catalogue.chapterType
        val body = FormBody.Builder().apply {
            add("action", "madara_load_more")
            add("page", (page - 1).toString())
            add("template", catalogue.ajaxTemplate)
            add("vars[paged]", "1")
            add("vars[template]", "archive")
            add("vars[posts_per_page]", catalogue.pageSize.toString())
            add("vars[post_type]", "wp-manga")
            add("vars[post_status]", "publish")
            add("vars[manga_archives_item_layout]", "big_thumbnail")

            if (chapterType != null) {
                add("vars[meta_query][0][key]", "_wp_manga_chapter_type")
                add("vars[meta_query][0][value]", chapterType)
            }

            when (mode) {
                BrowseMode.POPULAR -> sortByMeta("_wp_manga_views")
                BrowseMode.LATEST -> sortByMeta("_latest_update")
                BrowseMode.SEARCH -> addMadaraFilters(search.filters, if (chapterType != null) 1 else 0)
            }

            addQuery(search)
        }.build()

        val url = "$baseUrl/wp-admin/admin-ajax.php".toHttpUrl()
        val novels = pages.archive(client.post(url, xhrHeaders, body).asJsoup(), ::novelFromElement)

        return NovelsPage(novels, hasNextPage = novels.size == catalogue.pageSize)
    }
}

private fun FormBody.Builder.addQuery(search: AjaxSearch) {
    when {
        search.byAltTitle -> {
            add("vars[meta_query][alternative][key]", "_wp_manga_alternative")
            add("vars[meta_query][alternative][value]", search.query)
            add("vars[meta_query][alternative][compare]", "LIKE")
        }
        search.query.isNotBlank() -> add("vars[s]", search.query)
    }
}
