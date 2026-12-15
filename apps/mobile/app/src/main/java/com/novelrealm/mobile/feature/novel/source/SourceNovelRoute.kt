package com.novelrealm.mobile.feature.novel.source

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.feature.novel.detail.NovelPageRequest
import kotlinx.serialization.Serializable

/**
 * The page of a novel read on its site, which the server does not know yet: the novel at [url] on the source
 * [sourceId], with the [title] and cover its listing gave until the site answers, and the [memo] its source kept of it
 * there, as JSON.
 */
@Serializable
data class SourceNovelRoute(
    val sourceId: Long,
    val url: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val memo: String? = null,
) : NavKey

/**
 * The page of the server's novel [novelId] that takes the place of the page of the site once its sheet is reported,
 * with over it what the member opened: the reader on the chapter [chapterId], the page of the chapter on its site,
 * [sitePage], when the server holds no id for it, or the editor of their review when they [rate] the novel; the page
 * does what the bar asked, [request].
 */
data class SourceNovelHandover(
    val novelId: Long,
    val chapterId: Long? = null,
    val sitePage: SitePage? = null,
    val rate: Boolean = false,
    val request: NovelPageRequest? = null,
)

/** A page of a site the WebView opens: the page at [url], under the [title] of what it shows. */
data class SitePage(val url: String, val title: String)

/**
 * Where the page leads: a search of the sources, the browse of its source on a genre, the page of the site, and the
 * page of the novel once the server keeps it.
 */
data class SourceNovelNavigation(
    val onBack: () -> Unit,
    val onGlobalSearch: (query: String) -> Unit,
    val onGenre: (genre: String) -> Unit,
    val onOpenWebView: (url: String, title: String) -> Unit,
    val onReported: (SourceNovelHandover) -> Unit,
)
