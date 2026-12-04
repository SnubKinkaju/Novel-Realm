package com.novelrealm.mobile.feature.explore.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.feature.explore.editorial.NovelHeroCarousel
import com.novelrealm.mobile.feature.explore.editorial.NovelRow
import com.novelrealm.mobile.feature.explore.editorial.SectionHeader
import com.novelrealm.mobile.feature.explore.filters.ActiveFilterRow
import com.novelrealm.mobile.feature.explore.filters.GenreRow
import com.novelrealm.mobile.feature.explore.filters.SearchField
import com.novelrealm.mobile.feature.explore.results.catalogResultItems
import com.novelrealm.mobile.feature.explore.results.fullSpan

private const val HEADER_KEY = "header"
private const val HERO_KEY = "hero"
private const val SEARCH_KEY = "search"

private data class Shelf(val key: String, val title: String, val novels: List<NovelResponse>, val topPadding: Dp)

/**
 * The whole tab scrolls as one grid: the header, the showcase and the search are rows that span every column, then
 * come the cards. The grid insets everything by 16 dp, so the full-width rows add no horizontal padding of their own.
 */
@Composable
internal fun ExploreGrid(uiState: ExploreUiState, onAction: (ExploreAction) -> Unit, onOpenFilters: () -> Unit) {
    val gridState = rememberLazyGridState()
    LoadMoreEffect(gridState = gridState, onLoadMore = { onAction(ExploreAction.LoadMore) })

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 118.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        fullSpan(HEADER_KEY) {
            ExploreHeader(
                total = uiState.totalResults,
                showTotal = !uiState.showEditorial && uiState.novels.isNotEmpty(),
                filterActive = uiState.filter.isActive,
                onOpenFilters = onOpenFilters,
            )
        }

        if (uiState.showEditorial) showcaseItems(uiState, onAction)
        fullSpan(SEARCH_KEY) { CatalogSearch(uiState = uiState, onAction = onAction) }
        catalogResultItems(uiState, onAction)
    }
}

private fun LazyGridScope.showcaseItems(uiState: ExploreUiState, onAction: (ExploreAction) -> Unit) {
    val showcase = uiState.showcase

    if (showcase.featured.isNotEmpty()) {
        fullSpan(HERO_KEY) {
            NovelHeroCarousel(
                novels = showcase.featured,
                followedNovelIds = uiState.followedNovelIds,
                onAction = onAction,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }

    shelfItems(Shelf("popular", "Populaires", showcase.popular, topPadding = 8.dp), uiState, onAction)
    shelfItems(Shelf("recent", "Nouveautés", showcase.recent, topPadding = 12.dp), uiState, onAction)
}

private fun LazyGridScope.shelfItems(shelf: Shelf, uiState: ExploreUiState, onAction: (ExploreAction) -> Unit) {
    if (shelf.novels.isEmpty()) return
    fullSpan("h-${shelf.key}") {
        SectionHeader(title = shelf.title, modifier = Modifier.padding(top = shelf.topPadding))
    }

    fullSpan("row-${shelf.key}") {
        NovelRow(novels = shelf.novels, followedNovelIds = uiState.followedNovelIds, onAction = onAction)
    }
}

@Composable
private fun CatalogSearch(uiState: ExploreUiState, onAction: (ExploreAction) -> Unit) {
    Column {
        if (uiState.showEditorial) {
            SectionHeader(title = "Tout le catalogue", modifier = Modifier.padding(top = 16.dp))
            Spacer(Modifier.height(10.dp))
        }

        SearchField(
            query = uiState.filter.query,
            onQueryChange = { onAction(ExploreAction.ChangeQuery(it)) },
            modifier = Modifier.fillMaxWidth(),
        )

        if (uiState.genres.isNotEmpty()) {
            GenreRow(
                genres = uiState.genres,
                selectedGenreId = uiState.filter.genreId,
                onGenreSelect = { onAction(ExploreAction.SelectGenre(it)) },
            )
        }

        ActiveFilterRow(
            filter = uiState.filter,
            onSortSelect = { onAction(ExploreAction.SelectSort(it)) },
            onStatusSelect = { onAction(ExploreAction.SelectStatus(it)) },
        )
    }
}
