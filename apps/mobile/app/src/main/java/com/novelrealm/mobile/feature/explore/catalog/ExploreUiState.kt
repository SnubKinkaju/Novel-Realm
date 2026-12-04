package com.novelrealm.mobile.feature.explore.catalog

import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.feature.explore.filters.ExploreFilter

private const val FEATURED_COUNT = 5

/** [error] is a failure of the first page, with nothing to show; [pageError] one of a next page, under the novels. */
data class ExploreUiState(
    val novels: List<NovelResponse> = emptyList(),
    val genres: List<GenreResponse> = emptyList(),
    val filter: ExploreFilter = ExploreFilter(),
    val showcase: ExploreShowcase = ExploreShowcase(),
    val followedNovelIds: Set<Long> = emptySet(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val pageError: String? = null,
    val endReached: Boolean = false,
    val totalResults: Long = 0,
) {

    /** The showcase is for browsing: a search or a filter folds the screen to its results. */
    val showEditorial: Boolean
        get() = !filter.isActive && showcase.featured.isNotEmpty()

    val canLoadNextPage: Boolean
        get() = !isLoading && !isLoadingMore && !endReached

    fun loadingFirstPage(): ExploreUiState =
        copy(isLoading = true, isLoadingMore = false, error = null, pageError = null, endReached = false)

    fun loadingNextPage(): ExploreUiState = copy(isLoadingMore = true, pageError = null)

    /**
     * Paging by offset can return a novel twice when the catalogue changes between two pages, and a key used twice
     * crashes a lazy grid: the novels are kept distinct.
     */
    fun withPage(page: PageResponseNovelResponse, firstPage: Boolean): ExploreUiState {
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

/** The editorial entry of the tab, loaded once whatever the filter: the featured carousel and two rows. */
data class ExploreShowcase(
    val featured: List<NovelResponse> = emptyList(),
    val recent: List<NovelResponse> = emptyList(),
    val popular: List<NovelResponse> = emptyList(),
) {

    companion object {

        /**
         * The most followed novels are featured first, completed by the most recent when they are few. A featured
         * novel leaves the rows below, where it would show twice.
         */
        fun of(recent: List<NovelResponse>, popular: List<NovelResponse>): ExploreShowcase {
            val distinctRecent = recent.distinctBy { it.id }
            val distinctPopular = popular.distinctBy { it.id }
            val featured = (distinctPopular + distinctRecent).distinctBy { it.id }.take(FEATURED_COUNT)
            val featuredIds = featured.map { it.id }.toSet()

            return ExploreShowcase(
                featured = featured,
                recent = distinctRecent.filter { it.id !in featuredIds },
                popular = distinctPopular.filter { it.id !in featuredIds },
            )
        }
    }
}

private val PageResponseNovelResponse.isLastPage: Boolean get() = page >= totalPages - 1
