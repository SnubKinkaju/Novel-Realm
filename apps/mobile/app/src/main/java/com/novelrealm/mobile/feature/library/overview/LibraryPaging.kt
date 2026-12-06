package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.feature.library.cache.keepingNeighbour
import com.novelrealm.mobile.feature.library.cache.keepingPage
import com.novelrealm.mobile.feature.library.cache.loadedFor
import com.novelrealm.mobile.feature.library.tabs.libraryTabs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class LibraryPaging(
    private val scope: CoroutineScope,
    private val library: LibraryBrowseRepository,
    private val displayStore: LibraryDisplayStore,
    private val update: ((LibraryUiState) -> LibraryUiState) -> LibraryUiState,
) {
    private var pageJob: Job? = null

    fun browse(snapshot: LibraryUiState, requested: LibraryCriteria, refresh: Boolean = false): Job {
        pageJob?.cancel()

        val previous = snapshot.criteria
        val switching = previous.scope != requested.scope || previous.categoryId != requested.categoryId
        val criteria = if (switching) displayStore.sortFor(requested) else requested

        if (snapshot.filingShelfId == null) displayStore.rememberCriteria(criteria)

        val same = criteria.copy(page = 0) == snapshot.criteria.copy(page = 0)
        val first = if (refresh && same) criteria else criteria.copy(page = 0)
        update { it.loadingCriteria(first, same) }

        val job = scope.launch {
            when (val result = library.refreshItems(first)) {
                is ApiResult.Success -> prefetchNeighbours(update { it.withPage(first, result.data) })
                is ApiResult.Error -> update { it.copy(loading = false, refreshing = false,
                    error = result.libraryMessage(), offline = result.isConnectionFailure) }
            }
        }

        pageJob = job

        return job
    }

    /**
     * Loads the first page of the tabs on each side of the open one, so that even a first swipe shows novels, and
     * replaces the one a cold start read back from the device.
     */
    private fun prefetchNeighbours(state: LibraryUiState) {
        val browsing = state.filingShelfId == null && state.criteria.query.isBlank()
        val tabs = state.summary?.takeIf { browsing }?.let(::libraryTabs) ?: return
        val index = tabs.indexOfFirst { it.matches(state.criteria) }

        if (index < 0) return

        listOfNotNull(tabs.getOrNull(index - 1), tabs.getOrNull(index + 1))
            .map { displayStore.sortFor(state.criteria.copy(scope = it.scope, categoryId = it.id, page = 0)) }
            .filter { state.tabPages.loadedFor(it) == null }
            .forEach(::prefetch)
    }

    private fun prefetch(neighbour: LibraryCriteria) {
        scope.launch {
            val result = library.items(neighbour)

            if (result is ApiResult.Success) update { it.keepingNeighbour(neighbour, result.data) }
        }
    }

    fun loadMore(current: LibraryUiState) {
        if (!current.canLoadMore) return

        val next = current.criteria.copy(page = current.criteria.page + 1)
        update { it.copy(loadingMore = true, pageError = null) }
        pageJob = scope.launch {
            when (val result = library.items(next)) {
                is ApiResult.Success -> update {
                    val items = (it.items + result.data.items.content).distinctBy { item -> item.novel.id }
                    it.copy(criteria = next, result = result.data, items = items, loadingMore = false, error = null)
                        .keepingPage()
                }
                is ApiResult.Error -> update { it.copy(loadingMore = false, pageError = result.libraryMessage()) }
            }
        }
    }

    fun selectScope(current: LibraryUiState, invert: Boolean) {
        update { it.copy(rangeAnchor = null) }

        val page = current.result?.items ?: return

        if (current.criteria.page + 1 >= page.totalPages) {
            update { it.selectCategory(invert) }

            return
        }

        pageJob?.cancel()
        update { it.copy(loadingMore = true) }
        pageJob = scope.launch {
            val full = current.criteria.copy(page = page.totalPages - 1)

            when (val batch = library.refreshItems(full)) {
                is ApiResult.Error -> update { it.copy(loadingMore = false).withNotice(batch.libraryMessage()) }
                is ApiResult.Success -> update {
                    it.afterSelectionLoad(batch.data, current.selection, invert)
                }
            }
        }
    }
}

private fun LibraryUiState.withPage(first: LibraryCriteria, page: LibraryBrowseResponse): LibraryUiState {
    val items = page.items.content.distinctBy { it.novel.id }
    val visible = items.map { it.novel.id }.toSet()

    return copy(result = page, items = items, criteria = first.copy(page = page.items.page), loading = false,
        refreshing = false, error = null, lastSyncMillis = System.currentTimeMillis(),
        rangeAnchor = rangeAnchor?.takeIf { it.novelId in visible },
        selection = selection.filterTo(LinkedHashSet()) { it in visible }).keepingPage()
}

internal fun LibraryUiState.selectCategory(invert: Boolean) =
    copy(selection = if (invert) inverted() else allSelected(), rangeAnchor = null)

private fun LibraryUiState.afterSelectionLoad(batch: LibraryBrowseResponse, original: Set<Long>,
    invert: Boolean): LibraryUiState {
    val rows = batch.items
    val ready = copy(loadingMore = false, items = rows.content.distinctBy { it.novel.id },
        result = batch, criteria = criteria.copy(page = rows.page))

    return if (selection == original && rangeAnchor == null) ready.selectCategory(invert) else ready
}
