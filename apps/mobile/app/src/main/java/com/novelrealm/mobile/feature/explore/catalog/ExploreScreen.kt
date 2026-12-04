package com.novelrealm.mobile.feature.explore.catalog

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.sheet.SheetScrim
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.explore.filters.FilterSheet

private const val PREVIEW_NOVELS = 6L

@Composable
fun ExploreScreen(
    navigation: ExploreNavigation,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleStartEffect(viewModel) {
        viewModel.onAction(ExploreAction.TabShown)
        onStopOrDispose {}
    }

    ExploreContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                is ExploreAction.OpenNovel -> navigation.onOpenNovel(action.novelId)
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun ExploreContent(
    uiState: ExploreUiState,
    onAction: (ExploreAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filtersOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        ExploreBody(uiState = uiState, onAction = onAction, onOpenFilters = { filtersOpen = true })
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
                filter = uiState.filter,
                onAction = onAction,
                onReset = {
                    onAction(ExploreAction.ClearFilters)
                    filtersOpen = false
                },
            )
        }
    }
}

@Composable
private fun ExploreBody(uiState: ExploreUiState, onAction: (ExploreAction) -> Unit, onOpenFilters: () -> Unit) {
    val waitingFirstPage = uiState.isLoading && uiState.novels.isEmpty() && !uiState.showEditorial
    val failedFirstPage = uiState.error != null && uiState.novels.isEmpty()

    if (!waitingFirstPage && !failedFirstPage) {
        ExploreGrid(uiState = uiState, onAction = onAction, onOpenFilters = onOpenFilters)

        return
    }

    Column(Modifier.fillMaxSize()) {
        ExploreHeader(
            total = uiState.totalResults,
            showTotal = false,
            filterActive = uiState.filter.isActive,
            onOpenFilters = onOpenFilters,
        )

        if (waitingFirstPage) {
            LoadingScreen()
        } else {
            EmptyScreen(
                message = uiState.error.orEmpty(),
                actionLabel = "Réessayer",
                onAction = { onAction(ExploreAction.Retry) },
            )
        }
    }
}

/** The grid insets the header by 16 dp: a start of 4 dp aligns the title on the 20 dp of the sections. */
@Composable
internal fun ExploreHeader(
    total: Long,
    showTotal: Boolean,
    filterActive: Boolean,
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
                color = if (filterActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FiltersButton(filterActive = filterActive, onClick = onOpenFilters)
    }
}

@Composable
private fun FiltersButton(filterActive: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (filterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape,
        modifier = Modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.clickable(onClick = onClick)) {
            Icon(
                imageVector = if (filterActive) Icons.Filled.FilterListOff else Icons.Filled.FilterList,
                contentDescription = "Tri et filtres",
                tint = if (filterActive) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ExploreContentPreview() {
    val novels = (1L..PREVIEW_NOVELS).map {
        NovelResponse(
            author = "Autrice $it",
            coverImageUrl = null,
            createdAt = "",
            description = "",
            id = it,
            status = NovelStatus.ONGOING,
            title = "Roman $it",
        )
    }

    NovelRealmTheme {
        ExploreContent(uiState = ExploreUiState(novels = novels, totalResults = PREVIEW_NOVELS), onAction = {})
    }
}
