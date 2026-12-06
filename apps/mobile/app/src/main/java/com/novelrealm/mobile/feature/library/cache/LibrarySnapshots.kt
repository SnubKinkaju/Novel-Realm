package com.novelrealm.mobile.feature.library.cache

import com.novelrealm.mobile.core.data.library.display.LibrarySnapshot
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshotStore
import com.novelrealm.mobile.core.data.library.display.LibraryTabSnapshot
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.tabs.libraryTabs
import com.novelrealm.mobile.feature.library.tabs.tabKey
import kotlinx.coroutines.flow.StateFlow

/**
 * The state with the tabs the library last showed, while the server has not answered yet: the open tab draws its page,
 * the others are kept for the pager and for a swipe offline. A tab kept under other filters is left out.
 */
internal fun LibraryUiState.openedOn(snapshot: LibrarySnapshot?): LibraryUiState {
    val kept = snapshot?.takeIf { result == null } ?: return this
    val keys = libraryTabs(kept.summary).mapTo(HashSet()) { it.key }
    val pages = kept.tabs.filter { (key, tab) -> key in keys && criteria.sameFilters(tab.criteria) }
        .mapValues { (_, tab) -> tab.shown() }
    val seeded = copy(summary = summary ?: kept.summary, tabPages = pages + tabPages)

    return pages.keptFor(criteria)?.let { open -> seeded.copy(result = open.result, items = open.items) } ?: seeded
}

/** What a cold start can draw: the settled first page of each tab, outside a search and the filing of a shelf. */
internal fun LibraryUiState.keptTabs(): Map<String, LibraryTabPage> {
    if (filingShelfId != null || criteria.query.isNotBlank()) return emptyMap()

    return tabPages.filterValues { it.criteria.page == 0 && it.criteria.query.isBlank() }
}

/**
 * Writes the shelves and each tab page of the state as they change, starting from what the library [opened] on, and
 * forgets on the device the tabs the state stopped trusting.
 */
internal suspend fun StateFlow<LibraryUiState>.keepSnapshots(store: LibrarySnapshotStore, owner: Long?,
    opened: LibrarySnapshot?) {
    var shelves = opened?.summary
    var written = opened?.tabs.orEmpty().mapValues { (_, tab) -> tab.page }
    var previous = value

    collect { current ->
        val summary = current.summary

        if (summary != null && summary != shelves) {
            shelves = summary
            store.writeShelves(owner, summary, libraryTabs(summary).mapTo(HashSet()) { it.key })
        }

        val untrusted = previous.untrustedIn(current)
        previous = current
        store.forgetTabs(owner, untrusted)

        val tabs = current.keptTabs()
        tabs.filter { (key, tab) -> written[key] != tab.result }.forEach { (key, tab) ->
            store.writeTab(owner, key, LibraryTabSnapshot(tab.criteria, tab.result))
        }

        written = written - untrusted + tabs.mapValues { (_, tab) -> tab.result }
    }
}

/**
 * The tabs [next] dropped on the same filters, outside a search: a change to the shelves keeps only the open tab, since
 * the others may have gained or lost novels. A search, a filter or a sort of the open tab drops them too, without
 * making them wrong.
 */
private fun LibraryUiState.untrustedIn(next: LibraryUiState): Set<String> {
    val browsing = criteria.query.isBlank() && next.criteria.query.isBlank()
    val resorted = criteria.tabKey == next.criteria.tabKey && criteria.copy(page = 0) != next.criteria.copy(page = 0)

    if (!browsing || resorted || !criteria.sameFilters(next.criteria)) return emptySet()

    return tabPages.keys - next.tabPages.keys
}

private fun LibraryTabSnapshot.shown() =
    LibraryTabPage(criteria, page, page.items.content.distinctBy { it.novel.id }, stored = true)
