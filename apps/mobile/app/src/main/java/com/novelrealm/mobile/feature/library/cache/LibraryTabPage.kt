package com.novelrealm.mobile.feature.library.cache

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.tabs.tabKey

/**
 * What a tab last showed. The pager draws a tab it is not on from here, and a tab opened again starts from here while
 * the server is asked, so that a swipe shows no spinner for a tab already seen: Mihon keeps every category in memory.
 * A [stored] page was read back from the device at a cold start, and may be days old.
 */
data class LibraryTabPage(val criteria: LibraryCriteria, val result: LibraryBrowseResponse,
    val items: List<LibraryItemResponse>, val stored: Boolean = false)

/** The page kept for the tab of [criteria], when it answers the same filters and sort. */
internal fun Map<String, LibraryTabPage>.keptFor(criteria: LibraryCriteria): LibraryTabPage? =
    get(criteria.tabKey)?.takeIf { it.criteria.copy(page = 0) == criteria.copy(page = 0) }

/** The page kept for the tab of [criteria] when the server answered it since the library opened. */
internal fun Map<String, LibraryTabPage>.loadedFor(criteria: LibraryCriteria): LibraryTabPage? =
    keptFor(criteria)?.takeUnless { it.stored }

/** Whether the first page of [other] answers the filters of these criteria, whatever its tab and that tab's sort. */
internal fun LibraryCriteria.sameFilters(other: LibraryCriteria): Boolean = copy(scope = other.scope,
    categoryId = other.categoryId, sort = other.sort, descending = other.descending, seed = other.seed, page = 0) ==
    other.copy(page = 0)

/** The state with what it shows kept for its tab. */
internal fun LibraryUiState.keepingPage(): LibraryUiState {
    val shown = result ?: return this

    return copy(tabPages = tabPages + (criteria.tabKey to LibraryTabPage(criteria, shown, items)))
}

/** The state with the first page of a neighbour tab kept, unless the filters changed while it loaded. */
internal fun LibraryUiState.keepingNeighbour(neighbour: LibraryCriteria, page: LibraryBrowseResponse): LibraryUiState {
    if (!criteria.sameFilters(neighbour) || neighbour.tabKey == criteria.tabKey) return this

    val kept = LibraryTabPage(neighbour, page, page.items.content.distinctBy { it.novel.id })

    return copy(tabPages = tabPages + (neighbour.tabKey to kept))
}

/** After a change to the shelves, only the open tab is trusted: the others may have gained or lost novels. */
internal fun LibraryUiState.keepingOnlyOpenTab(): LibraryUiState =
    copy(tabPages = tabPages.filterKeys { it == criteria.tabKey })

/** The novels a tab other than the open one shows, or null when it was never loaded. */
internal fun LibraryUiState.keptItems(tabKey: String): List<LibraryItemResponse>? {
    val kept = tabPages[tabKey]?.items ?: return null

    return if (downloads.filtering) kept.filter(downloads::accepts) else kept
}
