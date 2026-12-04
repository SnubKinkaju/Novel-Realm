package com.novelrealm.mobile.ui.explore.catalog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.explore.editorial.NovelCardActions
import com.novelrealm.mobile.ui.explore.filters.FilterActions
import com.novelrealm.mobile.ui.explore.filters.FilterSheet
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.sheet.SheetScrim

@Composable
fun ExploreScreen(
    onNovelClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = viewModel {
        ExploreViewModel(ServiceLocator.novelRepository, ServiceLocator.libraryRepository)
    },
) {
    val state by viewModel.state.collectAsState()
    val followedNovelIds by viewModel.followedNovels.ids.collectAsState()
    var filtersOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.followedNovels.refreshOnReturn() }

    val filterActions = FilterActions(
        onQueryChange = viewModel::onQueryChange,
        onGenreSelect = viewModel::onGenreSelected,
        onSortSelect = viewModel::onSortSelected,
        onStatusSelect = viewModel::onStatusSelected,
        onClear = viewModel::clearFilters,
    )

    val actions = ExploreActions(
        filters = filterActions,
        novels = NovelCardActions(onNovelClick = onNovelClick, onToggleLibrary = viewModel.followedNovels::toggle),
        onOpenFilters = { filtersOpen = true },
        onLoadMore = viewModel::loadNextPage,
        onRetry = viewModel::refresh,
    )

    Box(modifier = modifier.fillMaxSize()) {
        ExploreBody(state = state, followedNovelIds = followedNovelIds, actions = actions)
        AnimatedVisibility(
            visible = filtersOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            SheetScrim(onDismiss = { filtersOpen = false }, modifier = Modifier.fillMaxSize())
        }

        AnimatedVisibility(
            visible = filtersOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FilterSheet(
                filters = state.filters,
                actions = filterActions,
                onReset = {
                    viewModel.clearFilters()
                    filtersOpen = false
                },
            )
        }
    }
}

@Composable
private fun ExploreBody(state: ExploreUiState, followedNovelIds: Set<Long>, actions: ExploreActions) {
    val waitingFirstPage = state.isLoading && state.novels.isEmpty() && !state.showEditorial
    val failedFirstPage = state.error != null && state.novels.isEmpty()

    if (!waitingFirstPage && !failedFirstPage) {
        ExploreGrid(state = state, followedNovelIds = followedNovelIds, actions = actions)

        return
    }

    Column(Modifier.fillMaxSize()) {
        ExploreHeader(
            total = state.totalResults,
            showTotal = false,
            filtersActive = state.filters.isActive,
            onOpenFilters = actions.onOpenFilters,
        )

        if (waitingFirstPage) {
            LoadingScreen()
        } else {
            EmptyScreen(message = state.error.orEmpty(), actionLabel = "Réessayer", onAction = actions.onRetry)
        }
    }
}

/** The grid insets the header by 16 dp: a start of 4 dp aligns the title on the 20 dp of the sections. */
@Composable
internal fun ExploreHeader(
    total: Long,
    showTotal: Boolean,
    filtersActive: Boolean,
    onOpenFilters: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Explorer",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = when {
                    !showTotal -> "Ta prochaine lecture t'attend"
                    total <= 1 -> "$total roman"
                    else -> "$total romans"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (filtersActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FiltersButton(filtersActive = filtersActive, onClick = onOpenFilters)
    }
}

@Composable
private fun FiltersButton(filtersActive: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (filtersActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape,
        modifier = Modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.clickable(onClick = onClick)) {
            Icon(
                imageVector = if (filtersActive) Icons.Filled.FilterListOff else Icons.Filled.FilterList,
                contentDescription = "Tri et filtres",
                tint = if (filtersActive) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
