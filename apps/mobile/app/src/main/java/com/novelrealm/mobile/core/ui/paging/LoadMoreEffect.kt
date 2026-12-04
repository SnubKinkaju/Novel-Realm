package com.novelrealm.mobile.core.ui.paging

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** How many items before the last one the next page is asked for, so that it arrives before the reader gets there. */
private const val PREFETCH_DISTANCE = 4

/** Asks for the next page once the list shows one of its last items. */
@Composable
fun LoadMoreEffect(listState: LazyListState, onLoadMore: () -> Unit) = LoadMoreEffect(onLoadMore) {
    val layout = listState.layoutInfo
    isNearEnd(lastVisible = layout.visibleItemsInfo.lastOrNull()?.index, total = layout.totalItemsCount)
}

/** Asks for the next page once the grid shows one of its last items. */
@Composable
fun LoadMoreEffect(gridState: LazyGridState, onLoadMore: () -> Unit) = LoadMoreEffect(onLoadMore) {
    val layout = gridState.layoutInfo
    isNearEnd(lastVisible = layout.visibleItemsInfo.lastOrNull()?.index, total = layout.totalItemsCount)
}

@Composable
private fun LoadMoreEffect(onLoadMore: () -> Unit, nearEnd: () -> Boolean) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val reachedEnd by remember { derivedStateOf(nearEnd) }
    LaunchedEffect(reachedEnd) { if (reachedEnd) currentOnLoadMore() }
}

private fun isNearEnd(lastVisible: Int?, total: Int): Boolean =
    total > 0 && lastVisible != null && lastVisible >= total - PREFETCH_DISTANCE
