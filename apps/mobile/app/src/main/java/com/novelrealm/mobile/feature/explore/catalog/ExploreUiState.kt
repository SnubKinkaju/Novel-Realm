package com.novelrealm.mobile.feature.explore.catalog

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.withoutStatus
import com.novelrealm.mobile.feature.explore.filters.ExploreFilter
import com.novelrealm.mobile.feature.explore.filters.ExploreFilters

data class ExploreUiState(
    val layout: BrowseLayout = BrowseLayout.Compact,
    val novels: List<NovelResponse> = emptyList(),
    val readers: List<MemberSummaryResponse> = emptyList(),
    val genres: List<GenreResponse> = emptyList(),
    val genreError: ApiResult.Error? = null,
    val genresLoading: Boolean = false,
    val filter: ExploreFilter = ExploreFilter(),
    val draft: ExploreFilters = filter.filters,
    val columns: GridColumns = GridColumns(),
    val tab: SearchTab = SearchTab.Novels,
    val searching: Boolean = false,
    val recentQueries: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: ApiResult.Error? = null,
    val pageError: ApiResult.Error? = null,
    val endReached: Boolean = false,
    val nextPage: Int = 0,
) {
    val showsSuggestions get() = searching && filter.query.isBlank() && recentQueries.isNotEmpty()

    val canLoadNextPage get() = tab == SearchTab.Novels && novels.isNotEmpty() && error == null &&
        !isLoading && !isLoadingMore && !endReached

    fun withPage(page: PageResponseNovelResponse, first: Boolean): ExploreUiState {
        val books = if (first) page.content else novels + page.content

        return copy(novels = books.distinctBy { it.id }, isLoading = false, isLoadingMore = false,
            endReached = page.page + 1 >= page.totalPages, error = null, pageError = null,
            nextPage = page.page + 1)
    }

    fun withFailure(failure: ApiResult.Error, first: Boolean): ExploreUiState =
        if (first) copy(isLoading = false, error = failure) else copy(isLoadingMore = false, pageError = failure)
}

internal fun ApiResult.Error.displayMessage() = when (code) {
    null -> withoutStatus("Connexion indisponible", undecoded = "Chargement impossible")
    java.net.HttpURLConnection.HTTP_UNAUTHORIZED -> "Veuillez vous reconnecter."
    else -> "Chargement impossible"
}

enum class BrowseLayout(val label: String) {
    Comfortable("Grille espacée"), Compact("Grille compacte"), List("Liste"),
}

/** The covers per row of the library, which Mihon's browse grids share: 0 fits as many as the width allows. */
data class GridColumns(val portrait: Int = 0, val landscape: Int = 0) {
    fun count(landscape: Boolean) = if (landscape) this.landscape else portrait
}

internal data class BrowseDisplay(val layout: BrowseLayout, val filed: Set<Long>, val columns: Int = 0,
    val scrollToTop: Flow<Unit> = emptyFlow())
