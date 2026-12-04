package com.novelrealm.mobile.ui.explore.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.GenreDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.ui.explore.editorial.ExploreShowcase
import com.novelrealm.mobile.ui.explore.editorial.NovelCardActions
import com.novelrealm.mobile.ui.explore.filters.ExploreFilters
import com.novelrealm.mobile.ui.explore.filters.FilterActions

/** [error] is a failure of the first page, with nothing to show; [pageError] one of a next page, under the novels. */
data class ExploreUiState(
    val novels: List<NovelDto> = emptyList(),
    val genres: List<GenreDto> = emptyList(),
    val filters: ExploreFilters = ExploreFilters(),
    val showcase: ExploreShowcase = ExploreShowcase(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val pageError: String? = null,
    val endReached: Boolean = false,
    val totalResults: Long = 0,
) {

    /** The showcase is for browsing: a search or a filter folds the screen to its results. */
    val showEditorial: Boolean
        get() = !filters.isActive && showcase.featured.isNotEmpty()

    val canLoadNextPage: Boolean
        get() = !isLoading && !isLoadingMore && !endReached

    /**
     * Paging by offset can return a novel twice when the catalogue changes between two pages, and a key used twice
     * crashes a lazy grid: the novels are kept distinct.
     */
    fun withPage(page: PageDto<NovelDto>, firstPage: Boolean): ExploreUiState {
        val shown = if (firstPage) page.content else novels + page.content
        return copy(
            novels = shown.distinctBy { it.id },
            isLoading = false,
            isLoadingMore = false,
            error = null,
            pageError = null,
            endReached = page.isLastPage,
            totalResults = page.totalElements,
        )
    }

    fun withFailure(message: String, firstPage: Boolean): ExploreUiState {
        val stopped = copy(isLoading = false, isLoadingMore = false)
        return if (firstPage) stopped.copy(error = message) else stopped.copy(pageError = message)
    }
}

data class ExploreActions(
    val filters: FilterActions,
    val novels: NovelCardActions,
    val onOpenFilters: () -> Unit,
    val onLoadMore: () -> Unit,
    val onRetry: () -> Unit,
)
