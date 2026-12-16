// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/library/components/LibraryContent.kt
// and LibraryTabs.kt.
// Modified for Novel Realm: manga renamed novel; the kit's tab row and pull to refresh; the pages and their events
// given as values; the pull to refresh shown only once the library update runs on the phone.
package com.novelrealm.mobile.feature.library.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.refresh.PullRefresh
import com.novelrealm.mobile.core.designsystem.refresh.PullRefreshSpec
import com.novelrealm.mobile.core.designsystem.tabs.CountedTab
import com.novelrealm.mobile.core.designsystem.tabs.ScrollableTabRow
import com.novelrealm.mobile.feature.library.grid.LibraryPager
import com.novelrealm.mobile.feature.library.grid.LibraryPages
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun LibraryContent(state: LibraryUiState, events: LibraryContentEvents, contentPadding: PaddingValues,
    modifier: Modifier = Modifier) {
    val direction = LocalLayoutDirection.current
    val categories = state.displayedCategories
    val pages = LibraryPages(categories, state::getItemsForCategory, state.display, state.selection,
        state.searchQuery, state.hasActiveFilters)

    Column(modifier.padding(top = contentPadding.calculateTopPadding(),
        start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction))) {
        val pagerState = rememberPagerState(state.coercedActiveCategoryIndex) { categories.size }
        val scope = rememberCoroutineScope()
        var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }
        val onChangeCurrentPage by rememberUpdatedState(events.onChangeCurrentPage)

        if (state.showTabRow) LibraryTabs(state, pagerState)

        val refresh = events.onRefresh
        PullRefresh(PullRefreshSpec(isRefreshing, enabled = refresh != null && state.selection.isEmpty(), onRefresh = {
            refresh?.invoke(categories.getOrNull(pagerState.currentPage))

            scope.launch {
                // A library update runs long: the indicator shows a second, then the notification follows it
                isRefreshing = true
                delay(1.seconds)
                isRefreshing = false
            }
        })) {
            LibraryPager(pagerState, pages, PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                events.onPage)
        }

        LaunchedEffect(pagerState) { snapshotFlow { pagerState.currentPage }.collect { onChangeCurrentPage(it) } }
    }
}

/** Mihon's tabs of the categories, with their counts when the member shows them. */
@Composable
private fun LibraryTabs(state: LibraryUiState, pagerState: PagerState) {
    val categories = state.displayedCategories
    val scope = rememberCoroutineScope()
    val defaultName = stringResource(R.string.library_default_shelf_label)
    val tabs = categories.map { category ->
        CountedTab(if (category.isSystemCategory) defaultName else category.name,
            state.getItemCountForCategory(category))
    }

    LaunchedEffect(categories) {
        if (categories.size <= pagerState.currentPage) pagerState.scrollToPage(categories.size - 1)
    }

    ScrollableTabRow(tabs, pagerState.currentPage, { scope.launch { pagerState.animateScrollToPage(it) } })
}
