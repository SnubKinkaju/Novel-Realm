package com.novelrealm.mobile.feature.novel.detail

import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import com.novelrealm.mobile.feature.novel.download.DownloadAmount
import kotlinx.serialization.Serializable

/**
 * The page of the novel [novelId], which does once what the page of its site asked before it: its sheet of [filters],
 * or the download of [download], [downloadCount] chapters for the custom amount.
 */
@Serializable
data class NovelDetailRoute(val novelId: Long, val filters: Boolean = false, val download: DownloadAmount? = null,
    val downloadCount: Int = 0) : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.Novel

    val request: NovelPageRequest?
        get() = NovelPageRequest(filters, download, downloadCount).takeIf { filters || download != null }
}

/** What the bar of a site's page asked, which the page of the server's novel does once its chapters arrive. */
data class NovelPageRequest(val filters: Boolean = false, val download: DownloadAmount? = null, val count: Int = 0) {
    fun routeOf(novelId: Long) = NovelDetailRoute(novelId, filters, download, count)
}

data class NovelDetailNavigation(
    val onBack: () -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long, fromTop: Boolean) -> Unit,
    val onOpenReviews: (novelId: Long, caughtUp: Boolean) -> Unit,
    val onSearch: (term: String, genreId: Long?) -> Unit,
    /** « Envoyer en message »: the root opens its sheet over the page. */
    val onSendTo: (MessageShareResponse) -> Unit = {},
    /** Mihon's migration of the novel to another source. */
    val onMigrate: (novelId: Long) -> Unit = {},
    /** Mihon's genre search in the source of the novel. */
    val onSourceGenre: (sourceId: Long, genre: String) -> Unit = { _, _ -> },
    val onOpenWebView: (url: String, title: String) -> Unit = { _, _ -> },
    /** What the page of the novel's site asked before this page took its place, done once the chapters arrive. */
    val opening: NovelPageRequest? = null,
)
