// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/updates/UpdatesScreen.kt and
// app/src/main/java/eu/kanade/tachiyomi/ui/updates/UpdatesTab.kt.
// Modified for Novel Realm: the filter, the library update and the selection in the bar « Récents » shares with
// History, as main's Updates placed them; no calendar until
// the upcoming screen is ported; the count of new chapters reset when the page of the pager shows and when it is left,
// as the tab's composition does.
package com.novelrealm.mobile.feature.updates.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionScopeActions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.refresh.PullRefresh
import com.novelrealm.mobile.core.designsystem.refresh.PullRefreshSpec
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.ui.noticequeue.RefreshNoticeEffect
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.selection.TabSelectionEffect
import com.novelrealm.mobile.feature.updates.filter.UpdatesFilterPanel
import com.novelrealm.mobile.feature.updates.rows.UpdatesLastUpdatedHeader
import com.novelrealm.mobile.feature.updates.rows.UpdatesRowTap
import com.novelrealm.mobile.feature.updates.rows.updatesLastUpdatedItem
import com.novelrealm.mobile.feature.updates.rows.updatesUiItems
import com.novelrealm.mobile.feature.updates.selection.UpdatesSelectionPanel
import kotlinx.coroutines.flow.dropWhile

private val NoInsets = WindowInsets(0, 0, 0, 0)

@Composable
fun UpdatesScreen(
    navigation: UpdatesNavigation,
    modifier: Modifier = Modifier,
    viewModel: UpdatesViewModel = viewModel(factory = UpdatesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val selecting = state.selectionMode
    val filterLabel = stringResource(R.string.common_filter_label)
    val updateLabel = stringResource(R.string.library_refresh_label)
    val bar = remember(selecting, state.hasActiveFilters, filterLabel, updateLabel, viewModel) {
        updatesBar(UpdatesBarSpec(selecting, state.hasActiveFilters, filterLabel, updateLabel),
            { state.selected.size }, viewModel::onAction)
    }

    RefreshNoticeEffect(state.refresh) { viewModel.onAction(UpdatesAction.RefreshShown(it)) }
    TabSelectionEffect(navigation.selection, { selecting }) { viewModel.onAction(UpdatesAction.SelectAll(false)) }
    SideEffect(bar, navigation.onBar) { navigation.onBar(bar) }
    LaunchedEffect(list, navigation.scrollToTop) { navigation.scrollToTop.collect { list.scrollToItem(0) } }
    UpdatesSeenEffect(navigation.shown) { viewModel.onAction(UpdatesAction.Seen) }

    BackHandler(selecting) { viewModel.onAction(UpdatesAction.SelectAll(false)) }

    UpdatesContent(state, { action ->
        when (action) {
            is UpdatesAction.OpenChapter -> navigation.onOpenChapter(action.chapterId)
            is UpdatesAction.OpenNovel -> navigation.onOpenNovel(action.novelId)
            else -> viewModel.onAction(action)
        }
    }, modifier, UpdatesChrome(list) {
        UpdatesSelectionPanel(state.selected, { viewModel.onAction(UpdatesAction.SelectAll(false)) })
    })

    if (state.filterOpen) UpdatesFilterPanel({ viewModel.onAction(UpdatesAction.DismissFilter) })
}

/**
 * As Mihon's Updates tab, the count of new chapters is reset when the page shows and again when it is left: by a swipe
 * or a tap on the other page, or by leaving the screen while it is shown.
 */
@Composable
private fun UpdatesSeenEffect(shown: () -> Boolean, onReset: () -> Unit) {
    val isShown by rememberUpdatedState(shown)
    val seen by rememberUpdatedState(onReset)

    LaunchedEffect(Unit) { snapshotFlow { isShown() }.dropWhile { !it }.collect { seen() } }
    DisposableEffect(Unit) { onDispose { if (isShown()) seen() } }
}

internal data class UpdatesChrome(val list: LazyListState, val bottomBar: @Composable () -> Unit = {})

/** Mihon's pull to refresh updates the whole library; the indicator shows a second, then the notification follows. */
@Composable
internal fun UpdatesContent(state: UpdatesUiState, onAction: (UpdatesAction) -> Unit, modifier: Modifier = Modifier,
    chrome: UpdatesChrome = UpdatesChrome(rememberLazyListState())) {
    val notices = NrNoticeQueue(listOfNotNull(state.refresh.notice)) { id, _ ->
        onAction(UpdatesAction.RefreshShown(id))
    }

    Scaffold(modifier, bars = ScaffoldBars(bottomBar = chrome.bottomBar, snackbarHost = { NrSnackbarHost(notices) }),
        options = ScaffoldOptions(contentWindowInsets = NoInsets)) { padding ->
        PullRefresh(PullRefreshSpec(state.refresh.pulling, enabled = !state.selectionMode, onRefresh = {
            onAction(UpdatesAction.Refresh(fromPull = true))
        }), Modifier.padding(padding)) {
            UpdatesBody(state, chrome.list, onAction)
        }
    }
}

@Composable
private fun UpdatesBody(state: UpdatesUiState, list: LazyListState, onAction: (UpdatesAction) -> Unit,
    modifier: Modifier = Modifier) {
    when {
        state.isLoading -> LoadingScreen(modifier)
        state.items.isEmpty() -> Column(modifier.fillMaxSize()) {
            UpdatesLastUpdatedHeader(state.lastUpdated, report = state.manualReport)

            val message = if (state.hasActiveFilters) R.string.updates_no_match_empty else R.string.updates_empty
            EmptyScreen(stringResource(message), Modifier.weight(1f))
        }
        else -> UpdatesList(state, list, onAction, modifier)
    }
}

@Composable
private fun UpdatesList(state: UpdatesUiState, list: LazyListState, onAction: (UpdatesAction) -> Unit,
    modifier: Modifier = Modifier) {
    val localDay = rememberLocalDay()
    val tap = { tap: UpdatesRowTap -> onAction(tap.toAction()) }

    VerticalFastScroller(list, modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            updatesLastUpdatedItem(state.lastUpdated, state.manualReport)
            updatesUiItems(state.uiModels, state.selectionMode, localDay, tap)
        }
    }
}

private fun UpdatesRowTap.toAction(): UpdatesAction = when (this) {
    is UpdatesRowTap.Open -> UpdatesAction.OpenChapter(update.chapterId)
    is UpdatesRowTap.Cover -> UpdatesAction.OpenNovel(novelId)
    is UpdatesRowTap.Select -> UpdatesAction.Select(chapterId, selected, fromLongPress)
    is UpdatesRowTap.Download -> UpdatesAction.Download(chapterId, tap)
}

/**
 * What the bar of Updates shows: whether chapters are selected, whether a filter holds, the filter's label, and the
 * start of the library update.
 */
private data class UpdatesBarSpec(val selecting: Boolean, val filtered: Boolean, val filterLabel: String,
    val updateLabel: String)

/**
 * The part of Updates in the bar it shares: Mihon's filter, tinted while one holds, and its update of the library, or
 * its selection bar while chapters are selected. The bar reads the count when it draws, so it follows the selection
 * without a new part.
 */
private fun updatesBar(spec: UpdatesBarSpec, count: () -> Int, onAction: (UpdatesAction) -> Unit) = NrPageBar(
    actions = {
        NrIconButton(NrIconButtonSpec(spec.filterLabel, Icons.Rounded.FilterList, highlighted = spec.filtered),
            { onAction(UpdatesAction.ShowFilter) })

        NrIconButton(NrIconButtonSpec(spec.updateLabel, Icons.Rounded.Refresh),
            { onAction(UpdatesAction.Refresh(fromPull = false)) })
    },
    mode = if (spec.selecting) {
        {
            SelectionAppBar(SelectionBarOptions(count(), { onAction(UpdatesAction.SelectAll(false)) }, NoInsets)) {
                SelectionScopeActions({ onAction(UpdatesAction.SelectAll(true)) }) {
                    onAction(UpdatesAction.InvertSelection)
                }
            }
        }
    } else null,
)
