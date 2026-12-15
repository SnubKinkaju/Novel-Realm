package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.behaviour.AltTitleRules
import com.novelrealm.mobile.core.data.source.behaviour.LockedChapterRule
import com.novelrealm.mobile.core.data.source.behaviour.LockedMode
import com.novelrealm.mobile.core.data.source.behaviour.NetworkRules
import com.novelrealm.mobile.core.data.source.text.ChapterTextRules
import com.novelrealm.mobile.core.data.source.theme.ChapterDateFormat
import com.novelrealm.mobile.core.data.source.theme.ThemeRules
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * The settings of a site of the lightnovelwp theme, `defaults` of `extensions/themes/lightnovelwp.json` with the
 * overrides of the site. The defaults below are those of the theme, which its file repeats.
 */
@Serializable
data class LightNovelWpSettings(
    val catalogue: LightNovelWpCatalogue = LightNovelWpCatalogue(),
    val details: LightNovelWpDetails = LightNovelWpDetails(),
    val chapters: LightNovelWpChapters = LightNovelWpChapters(),
    override val content: ChapterTextRules = ChapterTextRules(bodySelectors = listOf(".epcontent")),
    override val network: NetworkRules = NetworkRules(),
) : ThemeRules

/**
 * The listings of the site: the series under [seriesPath], `?page=2&order=popular`, ordered by [popularOrder] and
 * [latestOrder]; the cards, the first link of each with a title; the search, `/page/2/?s=...`, which takes no filter.
 */
@Serializable
data class LightNovelWpCatalogue(
    val seriesPath: String = "series",
    val popularOrder: String = "popular",
    val latestOrder: String = "update",
    val itemSelector: String = "article",
    val itemLinkSelector: String = "a[title]",
    val imageAttributes: List<String> = listOf("data-src", "data-lazy-src", "src"),
    val nextPageSelector: String = "div.pagination .next, div.hpage .r",
    val fetchFilters: Boolean = true,
)

/**
 * The page of a novel: its details in [seriesBlock], the block of a series page that a chapter page or another post
 * lacks, and the link of a chapter page to its series in [seriesLink], as keiyoushi's MangaThemesia reads them. [info]
 * lists elements written `Label: value`, read by the words of [labels]; a status the theme shows on its own is in
 * [status].
 */
@Serializable
data class LightNovelWpDetails(
    val seriesBlock: String = "div.bigcontent, div.animefull, div.main-info, div.postbody",
    val seriesLink: String = ".allc a[href]",
    val title: String = ".entry-title",
    val cover: String = ".ts-post-image",
    val genres: String = ".genxed a, .sertogenre a",
    val description: String = "div.entry-content, [itemprop=description]",
    val info: String = ".spe span, .serl",
    val status: String = "div.sertostat",
    val labels: InfoLabels = InfoLabels(),
    val altTitles: AltTitleRules = AltTitleRules(
        selector = ".alternative, .wd-full:contains(alt) span, .alter, .seriestualt",
        split = "[|/•,;]",
    ),
    val thumbnailTransforms: List<JsonElement> = emptyList(),
)

/** The labels of the author, the artist and the status in the info of a novel, in the languages of the sites. */
@Serializable
data class InfoLabels(
    val author: List<String> = emptyList(),
    val artist: List<String> = emptyList(),
    val status: List<String> = emptyList(),
)

/**
 * The chapter list of the page of a novel, `.eplister`, newest first unless [reverse]. A chapter whose number shows
 * [paidMark] or whose price is none of [freePrices] is a paid chapter, which [locked] leaves out or marks.
 */
@Serializable
data class LightNovelWpChapters(
    val listSelector: String = ".eplister li",
    val numberSelector: String = ".epl-num",
    val titleSelector: String = ".epl-title",
    val dateSelector: String = ".epl-date",
    val priceSelector: String = ".epl-price",
    val freePrices: List<String> = emptyList(),
    val paidMark: String = "\uD83D\uDD12",
    val date: ChapterDateFormat = ChapterDateFormat(),
    val reverse: Boolean = false,
    val locked: LockedChapterRule = LockedChapterRule(mode = LockedMode.MARK),
)
