// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryViewModel.kt
// (ItemPreferences, applyFilters and the search of the library flow).
// Modified for Novel Realm: manga renamed novel; no trackers and no local source, so no tracking filter and no local
// badge; the filters are functions of their own rather than members of the view model.
package com.novelrealm.mobile.feature.library.pipeline

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.feature.library.search.QueryNode

/** What the library reads of the preferences to filter its novels and draw their badges. */
@Immutable
data class ItemPreferences(
    val downloadBadge: Boolean = false,
    val unreadBadge: Boolean = true,
    val languageBadge: Boolean = false,
    val skipOutsideReleasePeriod: Boolean = false,
    val globalFilterDownloaded: Boolean = false,
    val filters: ItemFilters = ItemFilters(),
)

/** Mihon's six filters of the library, each off, keeping what matches, or keeping what does not. */
@Immutable
data class ItemFilters(
    val downloaded: TriStateFilter = TriStateFilter.DISABLED,
    val unread: TriStateFilter = TriStateFilter.DISABLED,
    val started: TriStateFilter = TriStateFilter.DISABLED,
    val bookmarked: TriStateFilter = TriStateFilter.DISABLED,
    val completed: TriStateFilter = TriStateFilter.DISABLED,
    val intervalCustom: TriStateFilter = TriStateFilter.DISABLED,
) {
    val active: Boolean
        get() = listOf(downloaded, unread, started, bookmarked, completed, intervalCustom)
            .any { it != TriStateFilter.DISABLED }
}

private val COMPLETED = SNovel.Status.COMPLETED.ordinal.toLong()

fun List<LibraryItem>.applyFilters(preferences: ItemPreferences): List<LibraryItem> {
    val filters = preferences.filters
    val filterDownloaded = if (preferences.globalFilterDownloaded) TriStateFilter.ENABLED_IS else filters.downloaded

    return filter { item ->
        val novel = item.libraryNovel

        applyFilter(filterDownloaded) { item.downloadCount > 0 } &&
            applyFilter(filters.unread) { novel.unreadCount > 0 } &&
            applyFilter(filters.started) { novel.hasStarted } &&
            applyFilter(filters.bookmarked) { novel.hasBookmarks } &&
            applyFilter(filters.completed) { novel.novel.status == COMPLETED } &&
            (!preferences.skipOutsideReleasePeriod || applyFilter(filters.intervalCustom) {
                novel.novel.fetchInterval < 0
            })
    }
}

/** The novels the search keeps: all of them for no search, else those [query] matches as Mihon's grammar reads it. */
fun List<LibraryItem>.applySearch(query: String?): List<LibraryItem> {
    if (query.isNullOrEmpty()) return this

    val queryNode = QueryNode.from(query)

    return filter { queryNode.matches(it) }
}

private inline fun applyFilter(filter: TriStateFilter, predicate: () -> Boolean): Boolean = when (filter) {
    TriStateFilter.DISABLED -> true
    TriStateFilter.ENABLED_IS -> predicate()
    TriStateFilter.ENABLED_NOT -> !predicate()
}
