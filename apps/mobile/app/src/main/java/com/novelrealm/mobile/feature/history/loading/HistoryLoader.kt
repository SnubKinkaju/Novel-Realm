package com.novelrealm.mobile.feature.history.loading

import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.mobile.core.data.history.HistorySnapshotStore
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerMessage
import com.novelrealm.mobile.core.network.presentationMessage
import com.novelrealm.mobile.feature.history.overview.HistoryUiState
import com.novelrealm.mobile.feature.history.overview.firstPage
import com.novelrealm.mobile.feature.history.overview.loadedNovels
import com.novelrealm.mobile.feature.history.overview.pageLoaded
import com.novelrealm.mobile.feature.history.overview.reloading
import com.novelrealm.mobile.feature.history.overview.restored
import com.novelrealm.mobile.feature.history.overview.withEarlier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Loads the pages of the history into [state], through [change]. A page holds the latest reading of each of its
 * novels, as Mihon's history does; the first page goes to disk for the next visit, and [snapshots] says when a return
 * need not ask again.
 */
internal class HistoryLoader(
    private val scope: CoroutineScope,
    private val state: StateFlow<HistoryUiState>,
    private val change: ((HistoryUiState) -> HistoryUiState) -> Unit,
    private val history: HistoryRepository,
    private val snapshots: HistorySnapshotStore,
) {
    private var nextPage = 0

    // Until a page answers, the list holds at most the page kept on disk: a refresh then reads that page alone.
    private var pageSize = Int.MAX_VALUE
    private var job: Job? = null
    private var answered = false

    /** Whether a return to the page must ask the server: the history is old, or the last load failed. */
    val stale: Boolean
        get() = !snapshots.fresh || state.value.isOffline || state.value.error != null

    /** Reads again every page the list holds, so that a return to a later day keeps it. */
    fun refresh() {
        job?.cancel()
        change { it.reloading() }

        val lastLoadedPage = (state.value.loadedNovels - 1).coerceAtLeast(0) / pageSize
        read(0..lastLoadedPage)
    }

    fun loadMore() {
        if (!state.value.canLoadMore) return

        change { it.copy(isLoadingMore = true, pageError = null) }
        read(nextPage..nextPage)
    }

    /** Draws the page kept on disk, unless the server answered first: an emptied history then stays empty. */
    fun restore(page: List<HistoryEntryResponse>) {
        if (!answered) change { it.restored(page) }
    }

    fun cancel() {
        job?.cancel()
    }

    /** Novels left the list: the next page follows what remains, and the disk keeps it. */
    suspend fun cleared() {
        val current = state.value

        nextPage = current.loadedNovels / pageSize
        snapshots.write(current.firstPage(pageSize))
    }

    /** Shows the earlier reading of each novel whose readings in the list are all hidden. */
    suspend fun reveal() {
        val current = state.value
        val earlier = history.earlierReadings(current.entries, current.hidden)

        change { it.withEarlier(earlier) }
    }

    private fun read(numbers: IntRange) {
        val mark = snapshots.mark()

        job = scope.launch {
            val result = history.getHistory(numbers)
            ensureActive()

            when (result) {
                is ApiResult.Success -> show(result.data, replace = numbers.first == 0, mark)
                is ApiResult.Error -> change {
                    val message = result.presentationMessage(ServerMessage)

                    if (it.isLoadingMore) it.copy(isLoadingMore = false, pageError = message)
                    else it.copy(isLoading = false, isRefreshing = false, error = message)
                }
            }
        }
    }

    private suspend fun show(page: PageResponseHistoryEntryResponse, replace: Boolean, mark: Long) {
        val current = state.value
        val rows = if (replace) page.content else current.entries + page.content
        val earlier = history.earlierReadings(rows, current.hidden)
        currentCoroutineContext().ensureActive()

        answered = true
        nextPage = page.page + 1
        pageSize = page.propertySize.coerceAtLeast(1)
        change { it.pageLoaded(page, rows).withEarlier(earlier) }

        if (replace) {
            snapshots.loaded(mark)
            snapshots.write(state.value.firstPage(pageSize))
        }
    }
}
