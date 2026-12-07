// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.history.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.designsystem.appbar.AppBarTitle
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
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
    val dispatch by rememberUpdatedState(onAction)
    val fetch = ui.canPrefetch && (rows.isEmpty() || !query.isNullOrBlank())
    val bar = remember(query != null) {
        historyBar({ search.value }, { search.value = it }, chrome.bell) { dispatch(HistoryAction.AskClearAll) }
    }

    LaunchedEffect(list, chrome.scrollToTop) { chrome.scrollToTop.collect { list.scrollToItem(0) } }
    LaunchedEffect(query) { if (query != null) list.scrollToItem(0) }
    SideEffect(fetch, ui.entries.size) { if (fetch) dispatch(HistoryAction.LoadMore) }
    SideEffect(bar, chrome.onBar) { chrome.onBar(bar) }

    Scaffold(modifier, bars = ScaffoldBars(snackbarHost = {
            val pending = ui.removals.associateBy { "${it.accountId}/${it.chapterId}/${it.readAt}" }
            NrSnackbarHost(NrNoticeQueue(pending.keys.map { NrNotice(it, "Lecture retirée", "Annuler") }) { id,
                result ->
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
            listOf(EmptyScreenCommand("Explorer", Icons.Rounded.Explore, openExplore))
        } else null

        EmptyScreen(if (query.isNullOrBlank()) "Rien de lu récemment" else "Aucun résultat trouvé", actions = actions)
    }
}

@Composable
private fun HistoryStatus(ui: HistoryUiState, empty: Boolean, action: (HistoryAction) -> Unit) {
    val inset = Modifier.padding(horizontal = 16.dp)

    Column {
        val error = ui.error.takeIf { ui.deletion == null } ?: ui.pageError.takeIf { empty }

        if (error != null) {
            Text(error, inset, color = MaterialTheme.colorScheme.error)

            val retry = if (ui.pageError != null) HistoryAction.LoadMore else HistoryAction.Refresh
            TextButton(onClick = { action(retry) }) { Text("Réessayer") }
        }
    }
}

@Composable
private fun HistoryDialog(target: HistoryDeletion, ui: HistoryUiState, action: (HistoryAction) -> Unit) {
    val global = target == HistoryDeletion.All
    val wholeNovel = !global
    val cancel = { action(HistoryAction.CancelClear) }
    val title = if (global) "Tout retirer" else "Supprimer"
    val confirmLabel = if (global) "Valider" else "Supprimer"
    val message = if (global) "Êtes-vous sûr(e) ? Tout l’historique et la progression seront effacés."
        else "Réinitialiser tous les chapitres de ce roman et effacer leur progression ?"

    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message)

                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { action(HistoryAction.ConfirmClear(wholeNovel)) },
                enabled = ui.canConfirm(wholeNovel)) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = cancel, enabled = !ui.deleting) { Text("Annuler") } },
    )
}

/**
 * Historique's part of the bar it shares: Mihon's search and « Effacer l'historique », or the open search. The bar
 * reads [query] when it draws, so typing reaches the field without handing a new part on each letter.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun historyBar(query: () -> String?, change: (String?) -> Unit, bell: () -> NotificationBellSpec?,
    onClear: () -> Unit) = NrPageBar(
    actions = {
        IconButton({ change("") }) { Icon(Icons.Rounded.Search, "Rechercher") }
        ClearHistoryButton(onClear)
    },
    mode = if (query() == null) null else {
        {
            SearchToolbar(query(), change, options = SearchToolbarOptions(titleContent = { AppBarTitle("Récents") },
                placeholderText = "Rechercher dans l’historique", windowInsets = WindowInsets(0, 0, 0, 0), actions = {
                    ClearHistoryButton(onClear)
                    NotificationBell(bell)
                }))
        }
    },
)

@Composable
private fun ClearHistoryButton(onClear: () -> Unit) {
    IconButton(onClick = onClear) { Icon(Icons.Outlined.DeleteSweep, "Effacer l’historique") }
}
