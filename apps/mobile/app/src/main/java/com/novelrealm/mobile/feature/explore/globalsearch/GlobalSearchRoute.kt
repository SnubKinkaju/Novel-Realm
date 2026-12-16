package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.novel.Novel
import kotlinx.serialization.Serializable

/** Mihon's global search: [query] on every source at once, the pinned ones by default. */
@Serializable
data class GlobalSearchRoute(val query: String = "") : NavKey

/** Where the search leads: a novel, its long press, which opens it too unless given, and a source. */
data class GlobalSearchNavigation(
    val onBack: () -> Unit,
    val onOpenNovel: (novel: Novel) -> Unit,
    val onOpenSource: (sourceId: Long, query: String) -> Unit,
    val onHoldNovel: ((novel: Novel) -> Unit)? = null,
)
