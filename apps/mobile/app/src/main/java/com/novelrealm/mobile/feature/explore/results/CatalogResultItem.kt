package com.novelrealm.mobile.feature.explore.results

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.ui.novel.NovelGridActions
import com.novelrealm.mobile.core.ui.novel.NovelGridCard
import com.novelrealm.mobile.core.ui.novel.NovelGridItem
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.editorial.novelStatusLabel

private const val EMPTY_KEY = "empty"
private const val LOADING_MORE_KEY = "loading-more"
private const val PAGE_ERROR_KEY = "page-error"
private const val END_KEY = "end"

private const val ENTRY_MILLIS = 320
private const val ENTRY_STAGGER_MILLIS = 28

/** The delay of an entry stops growing after this many cards, so that the bottom of a long page does not lag. */
private const val STAGGERED_CARDS = 12
private const val ENTRY_RISE_PIXELS = 26f
private const val END_ALPHA = 0.6f

internal fun LazyGridScope.fullSpan(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

/** The cards of the catalogue, then what its end shows: nothing found, the next page loading, failed, or the end. */
internal fun LazyGridScope.catalogResultItems(uiState: ExploreUiState, onAction: (ExploreAction) -> Unit) {
    if (uiState.novels.isEmpty() && !uiState.isLoading) {
        fullSpan(EMPTY_KEY) {
            EmptyResults(filterActive = uiState.filter.isActive, onClear = { onAction(ExploreAction.ClearFilters) })
        }
    } else {
        itemsIndexed(uiState.novels) { index, novel ->
            StaggeredCard(index = index) {
                CatalogCard(novel = novel, inLibrary = novel.id in uiState.followedNovelIds, onAction = onAction)
            }
        }
    }

    if (uiState.isLoadingMore) fullSpan(LOADING_MORE_KEY) { LoadingMore() }
    uiState.pageError?.let { message ->
        fullSpan(PAGE_ERROR_KEY) { PageError(message = message, onRetry = { onAction(ExploreAction.LoadMore) }) }
    }

    if (uiState.endReached && uiState.pageError == null && uiState.novels.isNotEmpty()) {
        fullSpan(END_KEY) { EndOfCatalogue() }
    }
}

@Composable
private fun CatalogCard(novel: NovelResponse, inLibrary: Boolean, onAction: (ExploreAction) -> Unit) {
    NovelGridItem(
        card = NovelGridCard(
            title = novel.title,
            coverUrl = novel.coverImageUrl,
            author = novel.author,
            statusLabel = novelStatusLabel(novel.status),
            inLibrary = inLibrary,
        ),
        actions = NovelGridActions(
            onClick = { onAction(ExploreAction.OpenNovel(novel.id)) },
            onToggleLibrary = { onAction(ExploreAction.ToggleLibrary(novel.id)) },
        ),
    )
}

@Composable
private fun StaggeredCard(index: Int, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = ENTRY_MILLIS,
                delayMillis = (index % STAGGERED_CARDS) * ENTRY_STAGGER_MILLIS,
            ),
        )
    }

    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * ENTRY_RISE_PIXELS
        },
    ) {
        content()
    }
}

@Composable
private fun LoadingMore() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun PageError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )

        TextButton(onClick = onRetry) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Charger la suite")
        }
    }
}

@Composable
private fun EndOfCatalogue() {
    Text(
        text = "— Fin du catalogue —",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = END_ALPHA),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
    )
}

@Composable
private fun EmptyResults(filterActive: Boolean, onClear: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
    ) {
        Text(
            text = if (filterActive) {
                "Aucun roman ne correspond.\nEssaie d'élargir la recherche."
            } else {
                "Le catalogue est vide pour l'instant."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (filterActive) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onClear) { Text("Réinitialiser les filtres") }
        }
    }
}
