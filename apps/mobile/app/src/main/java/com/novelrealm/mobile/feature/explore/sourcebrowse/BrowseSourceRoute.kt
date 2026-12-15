package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.serialization.Serializable

/**
 * The browse of the source [sourceId], as Mihon's `BrowseSourceScreen`: its popular novels, its latest when [latest],
 * or a search of [query], which a [genre] tap turns into the filter of that genre when the source has one.
 */
@Serializable
data class BrowseSourceRoute(
    val sourceId: Long,
    val latest: Boolean = false,
    val query: String? = null,
    val genre: Boolean = false,
) : NavKey

/** Where the browse leads: a novel, the page of the server's [knownId] when the server knows it, and its site. */
data class BrowseSourceNavigation(
    val onBack: () -> Unit,
    val onOpenNovel: (novel: SNovel, knownId: Long?) -> Unit,
    val onOpenWebView: (url: String, title: String) -> Unit,
)
