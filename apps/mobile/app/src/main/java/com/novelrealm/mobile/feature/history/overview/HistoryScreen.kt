// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.history.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.ui.notification.NotificationBell
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first

@Composable
fun HistoryScreen(
    navigation: HistoryNavigation,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val connected = networkAvailable()
    val seen = produceState(false, navigation.shown) { value = snapshotFlow(navigation.shown).first { it } }.value

    // On each start too: the shell stays composed under the reader, and a chapter read there belongs in the list.
    LifecycleStartEffect(viewModel, connected, seen) {
        if (seen) viewModel.onAction(if (connected) HistoryAction.Resume else HistoryAction.Disconnected)

        onStopOrDispose {}
    }

    HistoryContent(ui, {
        when (it) {
            HistoryAction.OpenExplore -> navigation.onOpenExplore()
            is HistoryAction.OpenNovel -> navigation.onOpenNovel(it.novelId)
            is HistoryAction.OpenReader -> navigation.onOpenReader(it.novelId, it.chapterId)
            else -> viewModel.onAction(it)
        }
    }, modifier, HistoryChrome(navigation.scrollToTop, navigation.onBar, navigation.bell))
}

/** The shell's request to bring the list to its top, where its part of the shared bar goes, and the shell's bell. */
internal data class HistoryChrome(val scrollToTop: Flow<Unit> = emptyFlow(), val onBar: (NrPageBar) -> Unit = {},
    val bell: () -> NotificationBellSpec? = { null })

internal fun historyMatches(entries: List<HistoryEntryResponse>, query: String?): List<HistoryEntryResponse> =
    entries.distinctBy { it.novelId }.filter { it.novelTitle.contains(query.orEmpty().trim(), ignoreCase = true) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryContent(ui: HistoryUiState, onAction: (HistoryAction) -> Unit, modifier: Modifier = Modifier,
    chrome: HistoryChrome = HistoryChrome()) {
    val search = rememberSaveable { mutableStateOf<String?>(null) }
    val query = search.value
    val list = rememberLazyListState()
    val rows = remember(ui.entries, ui.hidden, query) { historyMatches(ui.visibleEntries, query) }
    val searchDescription = stringResource(R.string.common_search)
    val recentTitle = stringResource(R.string.common_recents_title)
    val searchHint = stringResource(R.string.history_search_hint)
    val dispatch by rememberUpdatedState(onAction)
    val fetch = ui.canPrefetch && (rows.isEmpty() || !query.isNullOrBlank())
    val bar = remember(query != null, searchDescription, recentTitle, searchHint, chrome.bell) {
        historyBar(
            HistoryBarControls({ search.value }, { search.value = it }, chrome.bell,
                { dispatch(HistoryAction.AskClearAll) }),
            HistoryBarLabels(searchDescription, recentTitle, searchHint),
        )
    }

    LaunchedEffect(list, chrome.scrollToTop) { chrome.scrollToTop.collect { list.scrollToItem(0) } }
    LaunchedEffect(query) { if (query != null) list.scrollToItem(0) }
    SideEffect(fetch, ui.entries.size) { if (fetch) dispatch(HistoryAction.LoadMore) }
    SideEffect(bar, chrome.onBar) { chrome.onBar(bar) }

    Scaffold(modifier, bars = ScaffoldBars(snackbarHost = {
            val pending = ui.removals.associateBy { "${it.accountId}/${it.chapterId}/${it.readAt}" }
            val notices = pending.keys.map { id ->
                NrNotice(id, UiText.Resource(R.string.history_removed_message), UiText.Resource(R.string.common_undo))
            }

            NrSnackbarHost(NrNoticeQueue(notices) { id, result ->
                pending[id]?.let { onAction(HistoryAction.Resolve(it, result == NrNoticeResult.Performed)) }
            })
        }), options = ScaffoldOptions(contentWindowInsets = WindowInsets(0, 0, 0, 0))) { padding ->

        Column(Modifier.fillMaxSize().padding(padding)) {
            HistoryStatus(ui, rows.isEmpty(), onAction)

            when {
                rows.isNotEmpty() -> HistoryList(rows, ui, list, onAction)
                else -> HistoryPlaceholder(ui, query) { onAction(HistoryAction.OpenExplore) }
            }
        }
    }

    ui.deletion?.let { HistoryDialog(it, ui, onAction) }
}

@Composable
private fun HistoryPlaceholder(ui: HistoryUiState, query: String?, openExplore: () -> Unit) {
    if (ui.isLoading || ui.isLoadingMore || ui.canPrefetch) {
        LoadingScreen()
    } else if (ui.error == null && ui.pageError == null) {
        val actions = if (query == null && !ui.isOffline) {
            listOf(EmptyScreenCommand(stringResource(R.string.common_explore_title), Icons.Rounded.Explore,
                openExplore))
        } else null

        val messageId = if (query.isNullOrBlank()) R.string.history_empty else R.string.common_no_results_empty
        EmptyScreen(stringResource(messageId), actions = actions)
    }
}

@Composable
private fun HistoryStatus(ui: HistoryUiState, empty: Boolean, action: (HistoryAction) -> Unit) {
    val inset = Modifier.padding(horizontal = 16.dp)

    Column {
        val error = ui.error.takeIf { ui.deletion == null } ?: ui.pageError.takeIf { empty }

        if (error != null) {
            Text(error.resolve(), inset, color = MaterialTheme.colorScheme.error)

            val retry = if (ui.pageError != null) HistoryAction.LoadMore else HistoryAction.Refresh
            TextButton(onClick = { action(retry) }) { Text(stringResource(R.string.common_retry)) }
        }
    }
}

@Composable
private fun HistoryDialog(target: HistoryDeletion, ui: HistoryUiState, action: (HistoryAction) -> Unit) {
    val global = target == HistoryDeletion.All
    val wholeNovel = !global
    val cancel = { action(HistoryAction.CancelClear) }
    val title = stringResource(if (global) R.string.history_clear_all_title else R.string.common_delete)
    val confirmLabel = stringResource(if (global) R.string.history_clear_all_label else R.string.common_delete)
    val messageId = if (global) R.string.history_clear_all_confirm else R.string.history_clear_novel_confirm
    val message = stringResource(messageId)

    NrConfirmDialog(NrConfirmation(title, message, confirmLabel, destructive = true, busy = ui.deleting,
        error = ui.error?.resolve(), enabled = ui.canConfirm(wholeNovel)),
        NrConfirmEvents({ action(HistoryAction.ConfirmClear(wholeNovel)) }, cancel))
}

/**
 * History’s part of the shared bar: search and clear history, or the open search. The bar reads the query when it
 * draws, so typing does not hand a new bar to the shell on every letter.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun historyBar(controls: HistoryBarControls, labels: HistoryBarLabels) = NrPageBar(
    actions = {
        IconButton({ controls.change("") }) { Icon(Icons.Rounded.Search, labels.searchDescription) }
        ClearHistoryButton(controls.clear)
    },
    mode = if (controls.query() == null) null else {
        {
            SearchToolbar(controls.query(), controls.change,
                options = SearchToolbarOptions(titleContent = { AppBarTitle(labels.recentTitle) },
                    placeholderText = labels.searchHint, windowInsets = WindowInsets(0, 0, 0, 0), actions = {
                    ClearHistoryButton(controls.clear)
                    NotificationBell(controls.bell)
                }))
        }
    },
)

private data class HistoryBarControls(val query: () -> String?, val change: (String?) -> Unit,
    val bell: () -> NotificationBellSpec?, val clear: () -> Unit)

private data class HistoryBarLabels(val searchDescription: String, val recentTitle: String, val searchHint: String)

@Composable
private fun ClearHistoryButton(onClear: () -> Unit) {
    IconButton(onClick = onClear) { Icon(Icons.Outlined.DeleteSweep,
        stringResource(R.string.history_clear_description)) }
}
