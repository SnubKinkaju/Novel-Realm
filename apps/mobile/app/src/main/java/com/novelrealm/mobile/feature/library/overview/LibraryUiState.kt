package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.NovelResponse

/**
 * [readFractionByNovel] runs from 0 to 1 and feeds the progress bar of each cover. [statusFilter] is the ReadingStatus
 * id the library is filtered by, null showing every status.
 */
data class LibraryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val entries: List<LibraryEntryResponse> = emptyList(),
    val unreadByNovel: Map<Long, Long> = emptyMap(),
    val readFractionByNovel: Map<Long, Float> = emptyMap(),
    val categories: List<CategoryDetailResponse> = emptyList(),
    val statusFilter: String? = null,
)

/** The novels shown stay on screen while they reload. */
internal fun LibraryUiState.reloading(): LibraryUiState = copy(isLoading = entries.isEmpty(), error = null)

internal fun LibraryUiState.failed(message: String): LibraryUiState = copy(isLoading = false, error = message)

internal fun LibraryUiState.loaded(
    entries: List<LibraryEntryResponse>,
    summary: List<NovelProgressSummaryResponse>,
    categories: List<CategoryDetailResponse>,
): LibraryUiState = copy(
    isLoading = false,
    entries = entries,
    unreadByNovel = summary.associate { novel -> novel.novelId to novel.unreadChapters() },
    readFractionByNovel = summary
        .filter { novel -> novel.totalChapters > 0 }
        .associate { novel -> novel.novelId to novel.readChapters.toFloat() / novel.totalChapters },
    categories = categories,
)

/** The server takes the novel off every shelf too: the shelves drop it at once, not on the next load. */
internal fun LibraryUiState.withoutNovel(novelId: Long): LibraryUiState = copy(
    entries = entries.filterNot { it.novel.id == novelId },
    categories = categories.map { shelf -> shelf.copy(novels = shelf.novels.filterNot { it.id == novelId }) },
)

/** Files [novel] on the shelf [shelfId], or takes it off when it is there already. */
internal fun LibraryUiState.withShelfToggled(novel: NovelResponse, shelfId: Long): LibraryUiState = copy(
    categories = categories.map { category ->
        when {
            category.id != shelfId -> category
            category.holds(novel.id) -> category.copy(novels = category.novels.filterNot { it.id == novel.id })
            else -> category.copy(novels = category.novels + novel)
        }
    },
)

internal fun LibraryUiState.withShelf(shelf: CategoryDetailResponse): LibraryUiState =
    copy(categories = categories + shelf)

internal fun LibraryUiState.withShelfReplaced(shelf: CategoryDetailResponse): LibraryUiState =
    copy(categories = categories.map { if (it.id == shelf.id) shelf else it })

internal fun LibraryUiState.withoutShelf(shelfId: Long): LibraryUiState =
    copy(categories = categories.filterNot { it.id == shelfId })

internal fun CategoryDetailResponse.holds(novelId: Long): Boolean = novels.any { it.id == novelId }

private fun NovelProgressSummaryResponse.unreadChapters(): Long = (totalChapters - readChapters).coerceAtLeast(0)
