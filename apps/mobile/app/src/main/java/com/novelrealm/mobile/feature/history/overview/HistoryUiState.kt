package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.history.HiddenReading
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import java.time.Instant
import com.novelrealm.mobile.core.designsystem.text.UiText

sealed interface HistoryDeletion {
    data object All : HistoryDeletion
    data class Entry(val chapterId: Long) : HistoryDeletion
}

data class HistoryUiState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val entries: List<HistoryEntryResponse> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val pageError: UiText? = null,
    val deletion: HistoryDeletion? = null,
    val deleting: Boolean = false,
    val removals: List<HiddenReading> = emptyList(),
    val hidden: Map<Long, String> = emptyMap(),
    val libraryIds: Set<Long>? = null,
    val adding: Set<Long> = emptySet(),
) {
    internal val visibleEntries: List<HistoryEntryResponse>
        get() = entries.filterNot { hidden[it.chapterId] == it.readAt }

    internal val canPrefetch: Boolean
        get() = canLoadMore && pageError == null && error == null

    internal fun canConfirm(wholeNovel: Boolean): Boolean {
        val serverRequired = wholeNovel || deletion == HistoryDeletion.All

        return !deleting && !(isOffline && serverRequired)
    }

    internal val canLoadMore: Boolean
        get() = !isLoading && !isRefreshing && !isLoadingMore && !endReached && !isOffline && !deleting
}

internal fun HistoryUiState.reloading(): HistoryUiState = copy(
    isLoading = entries.isEmpty(), isRefreshing = entries.isNotEmpty(), isLoadingMore = false,
    isOffline = false, error = null, pageError = null,
)

/** The page [page] answered, its readings [rows] being every reading the list now holds. */
internal fun HistoryUiState.pageLoaded(page: PageResponseHistoryEntryResponse,
    rows: List<HistoryEntryResponse>): HistoryUiState = copy(
    isLoading = false, isRefreshing = false, isLoadingMore = false, error = null, pageError = null,
    entries = rows.distinctBy { it.chapterId }, endReached = page.page >= page.totalPages - 1,
)

/** Earlier readings of novels whose latest is hidden, merged in the order of the history. */
internal fun HistoryUiState.withEarlier(earlier: List<HistoryEntryResponse>): HistoryUiState =
    if (earlier.isEmpty()) this
    else copy(entries = (entries + earlier).distinctBy { it.chapterId }.sortedByDescending { Instant.parse(it.readAt) })

/** The page kept on disk, shown until the first answer; it asks for no next page before that answer. */
internal fun HistoryUiState.restored(page: List<HistoryEntryResponse>): HistoryUiState =
    if (entries.isNotEmpty() || page.isEmpty()) this else copy(entries = page, isLoading = false, endReached = true)

/** How many novels the list holds: a page of the history counts novels, not readings. */
internal val HistoryUiState.loadedNovels: Int
    get() = entries.distinctBy { it.novelId }.size

/** The readings of the first [size] novels, which the next visit draws before the network answers. */
internal fun HistoryUiState.firstPage(size: Int): List<HistoryEntryResponse> {
    val novels = entries.asSequence().map { it.novelId }.distinct().take(size).toSet()

    return entries.filter { it.novelId in novels }
}
