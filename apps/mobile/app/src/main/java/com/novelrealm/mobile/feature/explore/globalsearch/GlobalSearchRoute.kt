package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.serialization.Serializable

/** Mihon's global search: [query] on every source at once, the pinned ones by default. */
@Serializable
data class GlobalSearchRoute(val query: String = "") : NavKey

/** Where the search leads: a novel, the page of the server's [knownId] when the server knows it, and a source. */
data class GlobalSearchNavigation(
    val onBack: () -> Unit,
    val onOpenNovel: (sourceId: Long, novel: SNovel, knownId: Long?) -> Unit,
    val onOpenSource: (sourceId: Long, query: String) -> Unit,
)
