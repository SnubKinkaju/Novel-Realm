package com.novelrealm.mobile.feature.history

import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse

data class HistoryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val entries: List<HistoryEntryResponse> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
)

internal val HistoryUiState.canLoadMore: Boolean get() = !isLoading && !isLoadingMore && !endReached

/** The entries already shown stay on screen while they reload. */
internal fun HistoryUiState.reloading(): HistoryUiState =
    copy(isLoading = entries.isEmpty(), error = null, endReached = false)

internal fun HistoryUiState.firstPageLoaded(page: PageResponseHistoryEntryResponse): HistoryUiState =
    copy(isLoading = false, entries = page.content, endReached = page.isLastPage)

internal fun HistoryUiState.failed(message: String): HistoryUiState = copy(isLoading = false, error = message)

internal fun HistoryUiState.nextPageLoaded(page: PageResponseHistoryEntryResponse): HistoryUiState =
    copy(isLoadingMore = false, entries = entries + page.content, endReached = page.isLastPage)

internal fun HistoryUiState.cleared(): HistoryUiState = copy(entries = emptyList(), endReached = true)

internal fun HistoryUiState.withoutNovel(novelId: Long): HistoryUiState =
    copy(entries = entries.filterNot { it.novelId == novelId })

private val PageResponseHistoryEntryResponse.isLastPage: Boolean get() = page >= totalPages - 1
