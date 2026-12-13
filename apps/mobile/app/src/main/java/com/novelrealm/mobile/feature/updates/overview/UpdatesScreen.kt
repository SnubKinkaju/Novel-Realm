// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.updates.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.SelectionAppBar
import com.novelrealm.mobile.core.designsystem.appbar.SelectionBarOptions
import com.novelrealm.mobile.core.designsystem.appbar.SelectionScopeActions
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.refresh.PullRefresh
import com.novelrealm.mobile.core.designsystem.refresh.PullRefreshSpec
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.selection.TabSelectionEffect
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.resolve

private val NoInsets = WindowInsets(0, 0, 0, 0)

@Composable
fun UpdatesScreen(
    navigation: UpdatesNavigation,
    modifier: Modifier = Modifier,
    viewModel: UpdatesViewModel = viewModel(factory = UpdatesViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val selecting = state.selectionActive
    val refreshLabel = stringResource(R.string.updates_refresh_label)
    val bar = remember(selecting, refreshLabel) {
        updatesBar(selecting, { state }, refreshLabel) { viewModel.onAction(it) }
    }

    ReloadEffect { viewModel.onAction(UpdatesAction.Resume) }
    TabSelectionEffect(navigation.selection, { selecting }) { viewModel.onAction(UpdatesAction.ClearSelection) }
    SideEffect(bar, navigation.onBar) { navigation.onBar(bar) }
    LaunchedEffect(list, navigation.scrollToTop) { navigation.scrollToTop.collect { list.scrollToItem(0) } }
    BackHandler(selecting) { viewModel.onAction(UpdatesAction.ClearSelection) }

    UpdatesContent(state, list, { action ->
        viewModel.onAction(action)

        when (action) {
            is UpdatesAction.OpenNovel -> navigation.onOpenNovel(action.novelId)
            is UpdatesAction.OpenChapter -> navigation.onOpenReader(action.novelId, action.chapterId)
            else -> Unit
        }
    }, modifier)
}

/**
 * The part of « Nouveautés » in the bar it shares: Mihon's refresh, or its selection bar while chapters are selected.
 * The bar reads [state] when it draws, so the count follows the selection without handing a new part each time.
 */
private fun updatesBar(selecting: Boolean, state: () -> UpdatesUiState, refreshLabel: String,
    onAction: (UpdatesAction) -> Unit) = NrPageBar(
    actions = {
        IconButton({ onAction(UpdatesAction.Refresh) }) {
            Icon(Icons.Rounded.Refresh, refreshLabel)
        }
    },
    mode = if (selecting) {
        {
            SelectionAppBar(SelectionBarOptions(state().selection.size, { onAction(UpdatesAction.ClearSelection) },
                NoInsets)) {
                SelectionScopeActions({ onAction(UpdatesAction.SelectAll) }) {
                    onAction(UpdatesAction.InvertSelection)
                }
            }
        }
    } else null,
)

/** The pull is off while chapters are selected, as Mihon's. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdatesContent(state: UpdatesUiState, list: LazyListState, onAction: (UpdatesAction) -> Unit,
    modifier: Modifier = Modifier) {
    val queue = NrNoticeQueue(state.notices) { id, _ -> onAction(UpdatesAction.MessageShown(id)) }
    val pull = PullRefreshSpec(state.refreshing, !state.selectionActive, { onAction(UpdatesAction.Refresh) })
    val bars = ScaffoldBars(bottomBar = {
        SelectionActionBar(state.selectionActive, selectionCommands(state.selectionSummary(), onAction))
    }, snackbarHost = { NrSnackbarHost(queue) })

    Scaffold(modifier, bars = bars, options = ScaffoldOptions(contentWindowInsets = NoInsets)) { padding ->
        PullRefresh(pull, Modifier.fillMaxSize().padding(padding)) {
            UpdatesBody(state, list, onAction)
        }
    }
}

@Composable
private fun UpdatesBody(state: UpdatesUiState, list: LazyListState, onAction: (UpdatesAction) -> Unit) {
    when {
        state.isLoading -> LoadingScreen()
        state.items.isNotEmpty() -> UpdatesList(state.items, state.selectionActive, list, onAction)
        state.error != null -> EmptyScreen(state.error.resolve(), actionLabel = stringResource(R.string.common_retry)) {
            onAction(UpdatesAction.Refresh)
        }
        else -> EmptyScreen(stringResource(R.string.updates_empty), actions = null)
    }
}

/** Mihon's MangaBottomActionMenu for the updates: each action shows only when it changes something selected. */
@Composable
private fun selectionCommands(summary: UpdatesSelectionSummary, send: (UpdatesAction) -> Unit): List<SelectionCommand> {
    val bookmark = stringResource(R.string.novel_bookmark_chapter_label)
    val removeBookmark = stringResource(R.string.novel_remove_bookmark_label)
    val markRead = stringResource(R.string.common_mark_read)
    val markUnread = stringResource(R.string.common_mark_unread)
    val download = stringResource(R.string.common_download)
    val delete = stringResource(R.string.common_delete)

    return buildList {
    if (summary.bookmark) add(SelectionCommand(bookmark, Icons.Outlined.BookmarkAdd,
        { send(UpdatesAction.BookmarkSelected(true)) }))
    if (summary.removeBookmark) add(SelectionCommand(removeBookmark, Icons.Outlined.BookmarkRemove,
        { send(UpdatesAction.BookmarkSelected(false)) }))
    if (summary.markRead) add(SelectionCommand(markRead, Icons.Outlined.DoneAll,
        { send(UpdatesAction.MarkSelectedRead(true)) }))
    if (summary.markUnread) add(SelectionCommand(markUnread, Icons.Outlined.RemoveDone,
        { send(UpdatesAction.MarkSelectedRead(false)) }))
    if (summary.download) add(SelectionCommand(download, Icons.Outlined.Download,
        { send(UpdatesAction.DownloadSelected) }))
    if (summary.delete) add(SelectionCommand(delete, Icons.Outlined.Delete,
        { send(UpdatesAction.DeleteSelected) }))
    }
}
