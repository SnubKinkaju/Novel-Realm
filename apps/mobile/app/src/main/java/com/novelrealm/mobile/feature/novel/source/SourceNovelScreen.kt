// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/MangaScreen.kt (MangaScreen).
// Modified for Novel Realm: the page of a novel its site lists and the server does not keep, which gives its place to
// the page of the server's novel once reported, with the bar and the header of that page; one column only.
package com.novelrealm.mobile.feature.novel.source

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoiceDialog
import com.novelrealm.mobile.feature.novel.bars.DownloadMenu
import com.novelrealm.mobile.feature.novel.bars.NovelPageBar
import com.novelrealm.mobile.feature.novel.detail.NovelPageRequest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

@Composable
fun SourceNovelScreen(navigation: SourceNovelNavigation, modifier: Modifier = Modifier,
    viewModel: SourceNovelViewModel = viewModel(factory = SourceNovelViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val handover by rememberUpdatedState(state.handover)
    val onReported by rememberUpdatedState(navigation.onReported)
    val sitePage = state.sitePage

    LaunchedEffect(Unit) { onReported(snapshotFlow { handover }.filterNotNull().first()) }
    SideEffect(sitePage) {
        sitePage?.let { page ->
            navigation.onOpenWebView(page.url, page.title)
            viewModel.onAction(SourceNovelAction.SitePageOpened)
        }
    }

    SourceNovelContent(state, navigation, viewModel::onAction, modifier)
}

@Composable
internal fun SourceNovelContent(state: SourceNovelUiState, navigation: SourceNovelNavigation,
    onAction: (SourceNovelAction) -> Unit, modifier: Modifier = Modifier) {
    val notices = NrNoticeQueue(state.notices) { id, _ -> onAction(SourceNovelAction.NoticeShown(id)) }
    val day = rememberLocalDay()
    val list = rememberLazyListState()

    Scaffold(modifier, bars = ScaffoldBars(snackbarHost = { NrSnackbarHost(notices) }, topBar = {
        if (state.missing) {
            AppBar(state.sourceName, options = AppBarOptions(navigateUp = navigation.onBack))
        } else {
            NovelPageBar(state.novel.title, list, navigation.onBack) {
                SourceNovelBarActions(state, onAction)
            }
        }
    })) { padding ->
        if (state.missing) {
            EmptyScreen(stringResource(R.string.explore_source_missing_message), Modifier.padding(padding))
        } else {
            val direction = LocalLayoutDirection.current

            // As the server's page, the header reaches under the bar and the status bar, its backdrop with it.
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction), bottom = padding.calculateBottomPadding())) {
                sourceNovelItems(state, SourceNovelFrame(day, padding.calculateTopPadding()), navigation, onAction)
            }
        }
    }

    state.shelfChoices?.let { choices ->
        ShelfChoiceDialog(ShelfChoice(choices.shelves, emptySet(), enabled = !state.reporting),
            onConfirm = { draft -> onAction(SourceNovelAction.ChooseShelves(draft.present)) },
            onDismiss = { onAction(SourceNovelAction.DismissShelves) })
    }
}

/**
 * Mihon's bar of a manga not in the library: the download and the filter, which the page of the server's novel carries
 * out once the novel is reported, and the overflow with the refresh and the share.
 */
@Composable
private fun RowScope.SourceNovelBarActions(state: SourceNovelUiState, onAction: (SourceNovelAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val novel = state.novel

    if (state.reporting) NrProgress(Modifier.align(Alignment.CenterVertically).padding(horizontal = NrSpace.md))

    DownloadMenu(enabled = state.reportable) { request ->
        onAction(SourceNovelAction.AskServerPage(NovelPageRequest(download = request.amount, count = request.count)))
    }

    NrIconButton(NrIconButtonSpec(stringResource(R.string.common_filter_label), Icons.Outlined.FilterList,
        state = if (state.reportable) NrButtonStatus.Ready else NrButtonStatus.Disabled),
        { onAction(SourceNovelAction.AskServerPage(NovelPageRequest(filters = true))) })

    val refresh = NrMenuItemSpec(stringResource(R.string.novel_refresh_label), {
        open = false
        onAction(SourceNovelAction.Retry)
    })

    val shareLabel = stringResource(R.string.common_share)
    val share = state.webUrl?.let { url ->
        NrMenuItemSpec(shareLabel, {
            open = false

            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, novel.title).putExtra(Intent.EXTRA_TEXT, url)
            context.startActivity(Intent.createChooser(intent, null))
        })
    }

    NrMenu(NrMenuSpec(open, listOfNotNull(refresh, share)), { open = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.common_more_options_description),
            Icons.Outlined.MoreVert), { open = true })
    }
}
