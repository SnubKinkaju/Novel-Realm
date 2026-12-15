// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/:
// the constants of MadaraBase.kt, Madara.kt and MadaraNoAjax.kt that a site overrides.
// Modified for Novel Realm: read from the theme file of Madara and the file of each site rather than overridden in a
// Kotlin class; the defaults below are keiyoushi's, which the theme file repeats and a site file changes.
package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.behaviour.AltTitleRules
import com.novelrealm.mobile.core.data.source.behaviour.NetworkRules
import com.novelrealm.mobile.core.data.source.text.ChapterTextRules
import com.novelrealm.mobile.core.data.source.theme.ThemeRules
import com.novelrealm.mobile.core.data.source.wpmanga.WpMangaChapterRules
import com.novelrealm.mobile.core.data.source.wpmanga.WpMangaPageRules
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

private const val PAGE_SIZE = 25

private val IMAGE_ATTRIBUTES =
    listOf("data-src", "data-lazy-src", "data-lzl-src", "data-cfsrc", "data-manga-src", "srcset", "src")

/** The settings of a site of Madara, `defaults` of `extensions/themes/madara.json` with the overrides of the site. */
@Serializable
data class MadaraSettings(
    val site: MadaraSite = MadaraSite(),
    val catalogue: MadaraCatalogue = MadaraCatalogue(),
    val details: MadaraDetails = MadaraDetails(),
    val chapters: WpMangaChapterRules = WpMangaChapterRules(),
    override val content: ChapterTextRules = ChapterTextRules(
        bodySelectors = listOf(".reading-content .text-left", ".reading-content"),
        imageAttributes = IMAGE_ATTRIBUTES,
        lockedSelector = ".content-blocked.login-required",
    ),
    val chapterPage: WpMangaPageRules = WpMangaPageRules(),
    override val network: NetworkRules = NetworkRules(),
) : ThemeRules

/**
 * The paths of the site: [contentPath] for the novels (keiyoushi's `mangaSubString`), [genrePath] for the genres
 * (`genreDirectory`), the archive found from the home page when [archivePathFromHome]; [usesPostId] when the site has
 * WordPress post ids to fall back on (`supportsPostId`), and [sendViewCount] to count the views as the site does.
 */
@Serializable
data class MadaraSite(
    val contentPath: String = "manga",
    val genrePath: String = "manga-genre",
    val archivePathFromHome: Boolean = false,
    val usesPostId: Boolean = true,
    val sendViewCount: Boolean = true,
)

/** Which class reads the catalogue: the `admin-ajax.php` of Madara, or the archive pages of MadaraNoAjax. */
@Serializable
enum class CatalogueMode {
    @SerialName("ajax")
    AJAX,

    @SerialName("html")
    HTML,
}

/**
 * The listings of the site. [chapterType] is the `_wp_manga_chapter_type` the catalogue keeps, `text` for novels and
 * null for a site that does not flag its works (keiyoushi's `filterNonMangaItems`).
 */
@Serializable
data class MadaraCatalogue(
    val mode: CatalogueMode = CatalogueMode.AJAX,
    val ajaxTemplate: String = "madara-core/content/content-archive",
    val pageSize: Int = PAGE_SIZE,
    val latest: Boolean = true,
    val chapterType: String? = "manga",
    val orderParam: String = "m_orderby",
    val searchParam: String = "s",
    val itemSelector: String = "div.page-item-detail, .manga__item, .c-tabs-item__content",
    val itemLinkSelector: String = ".post-title a",
    val searchCardSelector: String = ".c-tabs-item__content",
    val nextPageSelector: String = "div.nav-previous, a.nextpostslink, #navigation-ajax",
    val searchByAltTitles: Boolean = true,
    val filters: MadaraFilterRules = MadaraFilterRules(),
)

/** Whether the search has filters, and the genres of the site fetched from [genresSelector] of its archive. */
@Serializable
data class MadaraFilterRules(
    val enabled: Boolean = true,
    val fetchGenres: Boolean = true,
    val genresSelector: String = "div.genres",
)

/** The selectors of the page of a novel, keiyoushi's `mangaDetailsSelector*`. */
@Serializable
data class MadaraDetails(
    val title: String = "div.post-title h3, div.post-title h1, #manga-title > h1",
    val titleHasTypeSuffix: Boolean = false,
    val author: String = "div.author-content > a, div.manga-authors > a",
    val artist: String = "div.artist-content > a",
    val status: String = "div.summary-content, div.summary-heading:contains(Status) + div",
    val description: String = "div.description-summary div.summary__content, " +
        "div.summary_content div.post-content_item > h5 + div, div.summary_content div.manga-excerpt",
    val thumbnail: String = "div.summary_image img",
    val genres: String = "div.genres-content a",
    val tags: String = "div.tags-content a",
    val type: String = ".post-content_item:contains(Type) .summary-content",
    val altTitles: AltTitleRules = AltTitleRules(".post-content_item:contains(Alt) .summary-content"),
    val imageAttributes: List<String> = IMAGE_ATTRIBUTES,
    val thumbnailTransforms: List<JsonElement> = emptyList(),
)
