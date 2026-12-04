package com.novelrealm.mobile.ui.explore.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.ui.explore.editorial.ExploreShowcase
import com.novelrealm.mobile.ui.explore.editorial.NovelCardActions
import com.novelrealm.mobile.ui.explore.editorial.NovelHeroCarousel
import com.novelrealm.mobile.ui.explore.editorial.NovelRow
import com.novelrealm.mobile.ui.explore.editorial.SectionHeader
import com.novelrealm.mobile.ui.explore.filters.ActiveFilterRow
import com.novelrealm.mobile.ui.explore.filters.FilterActions
import com.novelrealm.mobile.ui.explore.filters.GenreStrip
import com.novelrealm.mobile.ui.explore.filters.SearchField
import com.novelrealm.mobile.ui.paging.LoadMoreNearEnd


private const val HEADER_KEY = "header"
private const val HERO_KEY = "hero"
private const val SEARCH_KEY = "search"

private data class Shelf(val key: String, val title: String, val novels: List<NovelDto>, val topPadding: Dp)

/**
 * The whole tab scrolls as one grid: the header, the showcase and the search are rows that span every column, then
 * come the cards. The grid insets everything by 16 dp, so the full-width rows add no horizontal padding of their own.
 */
@Composable
internal fun ExploreGrid(state: ExploreUiState, followedNovelIds: Set<Long>, actions: ExploreActions) {
    val gridState = rememberLazyGridState()
    LoadMoreNearEnd(gridState = gridState, onLoadMore = actions.onLoadMore)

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
                total = state.totalResults,
                showTotal = !state.showEditorial && state.novels.isNotEmpty(),
                filtersActive = state.filters.isActive,
                onOpenFilters = actions.onOpenFilters,
            )
        }
        if (state.showEditorial) showcaseItems(state.showcase, followedNovelIds, actions.novels)
        fullSpan(SEARCH_KEY) { CatalogSearch(state = state, actions = actions.filters) }
        resultItems(state, followedNovelIds, actions)
    }
}

internal fun LazyGridScope.fullSpan(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.showcaseItems(
    showcase: ExploreShowcase,
    followedNovelIds: Set<Long>,
    actions: NovelCardActions,
) {
    if (showcase.featured.isNotEmpty()) {
        fullSpan(HERO_KEY) {
            NovelHeroCarousel(
                novels = showcase.featured,
                followedNovelIds = followedNovelIds,
                actions = actions,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
    shelfItems(Shelf("popular", "Populaires", showcase.popular, topPadding = 8.dp), followedNovelIds, actions)
    shelfItems(Shelf("recent", "Nouveautés", showcase.recent, topPadding = 12.dp), followedNovelIds, actions)
}

private fun LazyGridScope.shelfItems(shelf: Shelf, followedNovelIds: Set<Long>, actions: NovelCardActions) {
    if (shelf.novels.isEmpty()) return
    fullSpan("h-${shelf.key}") {
        SectionHeader(title = shelf.title, modifier = Modifier.padding(top = shelf.topPadding))
    }
    fullSpan("row-${shelf.key}") {
        NovelRow(novels = shelf.novels, followedNovelIds = followedNovelIds, actions = actions)
    }
}

@Composable
private fun CatalogSearch(state: ExploreUiState, actions: FilterActions) {
    Column {
        if (state.showEditorial) {
            SectionHeader(title = "Tout le catalogue", modifier = Modifier.padding(top = 16.dp))
            Spacer(Modifier.height(10.dp))
        }
        SearchField(
            query = state.filters.query,
            onQueryChange = actions.onQueryChange,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.genres.isNotEmpty()) {
            GenreStrip(
                genres = state.genres,
                selectedGenreId = state.filters.genreId,
                onGenreSelect = actions.onGenreSelect,
            )
        }
        ActiveFilterRow(filters = state.filters, actions = actions)
    }
}
