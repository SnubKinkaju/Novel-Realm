package com.novelrealm.mobile.feature.library.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.novel.NovelGridActions
import com.novelrealm.mobile.core.ui.novel.NovelGridCard
import com.novelrealm.mobile.core.ui.novel.NovelGridItem
import com.novelrealm.mobile.feature.library.tabs.LibraryTab
import com.novelrealm.mobile.feature.library.tabs.emptyTabMessage

private const val RETRY_LABEL = "Réessayer"

private val CoverMinWidth = 118.dp

internal data class LibraryPages(val tabs: List<LibraryTab>, val pagerState: PagerState)

/** [onLongPress] opens the quick actions of a novel. */
@Composable
internal fun LibraryBody(
    uiState: LibraryUiState,
    pages: LibraryPages,
    onAction: (LibraryAction) -> Unit,
    onLongPress: (NovelResponse) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            uiState.isLoading && uiState.entries.isEmpty() -> LoadingScreen()
            uiState.error != null && uiState.entries.isEmpty() -> EmptyScreen(
                message = uiState.error,
                actionLabel = RETRY_LABEL,
                onAction = { onAction(LibraryAction.Refresh) },
            )
            else -> LibraryPager(uiState = uiState, pages = pages, onAction = onAction, onLongPress = onLongPress)
        }
    }
}

@Composable
private fun LibraryPager(
    uiState: LibraryUiState,
    pages: LibraryPages,
    onAction: (LibraryAction) -> Unit,
    onLongPress: (NovelResponse) -> Unit,
) {
    HorizontalPager(state = pages.pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
        val tab = pages.tabs.getOrNull(page) ?: return@HorizontalPager

        if (tab.novels.isEmpty()) {
            EmptyScreen(message = emptyTabMessage(tab, uiState.entries.isEmpty(), uiState.statusFilter))
        } else {
            LibraryGrid(novels = tab.novels, uiState = uiState, onAction = onAction, onLongPress = onLongPress)
        }
    }
}

@Composable
private fun LibraryGrid(
    novels: List<NovelResponse>,
    uiState: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onLongPress: (NovelResponse) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CoverMinWidth),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items = novels, key = { it.id }) { novel ->
            NovelGridItem(
                card = NovelGridCard(
                    title = novel.title,
                    coverUrl = novel.coverImageUrl,
                    unreadCount = uiState.unreadByNovel[novel.id] ?: 0L,
                    readFraction = uiState.readFractionByNovel[novel.id],
                ),
                actions = NovelGridActions(
                    onClick = { onAction(LibraryAction.OpenNovel(novel.id)) },
                    onLongClick = { onLongPress(novel) },
                ),
            )
        }
    }
}
