// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.download.queue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadWait
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.badge.Pill
import com.novelrealm.mobile.core.designsystem.button.FloatingButtonSpec
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.reorder.rememberNrReorderState
import com.novelrealm.mobile.core.designsystem.reorder.reorderHandle
import com.novelrealm.mobile.core.designsystem.reorder.reorderableItem
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.R

private const val PILL_ALPHA_DARK = 0.12f
private const val PILL_ALPHA_LIGHT = 0.08f

@Composable
fun DownloadQueueScreen(navigation: DownloadQueueNavigation, modifier: Modifier = Modifier,
    viewModel: DownloadQueueViewModel = viewModel(factory = DownloadQueueViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    DownloadQueueContent(state, navigation, { viewModel.onAction(it) }, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadQueueContent(state: DownloadQueueUiState, navigation: DownloadQueueNavigation,
    onAction: (DownloadQueueAction) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        AppBar(titleContent = { QueueTitle(state.items.size) }, options = AppBarOptions(
            navigateUp = navigation.onBack, scrollBehavior = scroll, actions = {
                if (!state.isEmpty) {
                    SortMenu(onAction)
                    CancelMenu(onAction)
                }
            }))
    }, floatingActionButton = { PauseButton(state, list, onAction) })) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.waiting?.let { WaitingNotice(it, navigation.onSettings) }

            if (state.isEmpty) {
                EmptyScreen(stringResource(R.string.download_queue_empty), actions = null)
            } else {
                QueueList(state.items, list, onAction)
            }
        }
    }
}

@Composable
private fun QueueTitle(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.download_queue_title), Modifier.weight(1f, fill = false), maxLines = 1,
            overflow = TextOverflow.Ellipsis)

        if (count > 0) {
            val alpha = if (isSystemInDarkTheme()) PILL_ALPHA_DARK else PILL_ALPHA_LIGHT

            Pill("$count", color = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp))
        }
    }
}

/** Mihon's sort menu, whose two orders open their two directions. */
@Composable
private fun SortMenu(onAction: (DownloadQueueAction) -> Unit) {
    var sorting by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf<Boolean?>(null) }
    val pick = { sort: QueueSort ->
        group = null
        onAction(DownloadQueueAction.Sort(sort))
    }

    Box {
        IconButton({ sorting = true }) { Icon(Icons.AutoMirrored.Rounded.Sort,
            stringResource(R.string.download_queue_sort_description)) }
        DropdownMenu(sorting, { sorting = false }) {
            SortGroup(stringResource(R.string.download_queue_sort_date_label)) {
                sorting = false
                group = true
            }

            SortGroup(stringResource(R.string.download_queue_sort_chapter_label)) {
                sorting = false
                group = false
            }
        }

        DropdownMenu(group != null, { group = null }) {
            val byDate = group == true
            val choices = if (byDate) listOf(stringResource(R.string.download_queue_newest_label) to QueueSort.NEWEST,
                stringResource(R.string.download_queue_oldest_label) to QueueSort.OLDEST)
                else listOf(stringResource(R.string.download_queue_ascending_label) to QueueSort.NUMBER_ASCENDING,
                    stringResource(R.string.download_queue_descending_label) to QueueSort.NUMBER_DESCENDING)

            choices.forEach { (label, sort) -> DropdownMenuItem({ Text(label) }, { pick(sort) }) }
        }
    }
}

/** Mihon's overflow, which cancels everything. */
@Composable
private fun CancelMenu(onAction: (DownloadQueueAction) -> Unit) {
    var overflow by remember { mutableStateOf(false) }

    Box {
        IconButton({ overflow = true }) { Icon(Icons.Rounded.MoreVert,
            stringResource(R.string.common_more_options_description)) }
        DropdownMenu(overflow, { overflow = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.download_queue_cancel_all_label)) }, {
                overflow = false
                onAction(DownloadQueueAction.CancelAll)
            })
        }
    }
}

@Composable
private fun SortGroup(label: String, onClick: () -> Unit) {
    DropdownMenuItem({ Text(label) }, onClick, trailingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowRight, null) })
}

@Composable
private fun PauseButton(state: DownloadQueueUiState, list: LazyListState, onAction: (DownloadQueueAction) -> Unit) {
    val pause = state.canPause
    val action = if (pause) {
        FloatingButtonSpec(stringResource(R.string.download_queue_pause_label), Icons.Rounded.Pause) {
            onAction(DownloadQueueAction.Pause)
        }
    } else {
        FloatingButtonSpec(stringResource(R.string.common_resume), Icons.Rounded.PlayArrow) {
            onAction(DownloadQueueAction.Resume)
        }
    }

    AnimatedVisibility(!state.isEmpty, enter = scaleIn(), exit = scaleOut()) {
        ScrollFloatingActionButton(action, list)
    }
}

/** Why the queue does not download, as Mihon's warning says it; a tap opens the settings that can lift it. */
@Composable
private fun WaitingNotice(reason: DownloadWait, onSettings: () -> Unit) {
    val text = when (reason) {
        DownloadWait.NO_NETWORK -> stringResource(R.string.download_queue_wait_network)
        DownloadWait.NO_WIFI -> stringResource(R.string.download_queue_wait_wifi)
    }

    Row(Modifier.fillMaxWidth().clickable(enabled = reason == DownloadWait.NO_WIFI, onClick = onSettings)
        .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.WifiOff, null, Modifier.padding(end = MaterialTheme.padding.medium),
            tint = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QueueList(items: List<ChapterDownload>, list: LazyListState, onAction: (DownloadQueueAction) -> Unit) {
    val reorder = rememberNrReorderState(items, list, ChapterDownload::chapterId) { from, to ->
        val ids = items.map { it.chapterId }.toMutableList()

        ids.add(to, ids.removeAt(from))
        onAction(DownloadQueueAction.Reorder(ids))
    }

    val rows = reorder.items

    LazyColumn(Modifier.fillMaxSize(), state = list) {
        itemsIndexed(rows, key = { _, download -> download.chapterId }) { index, download ->
            val key = download.chapterId
            val place = QueueRowPlace(index == 0, index == rows.lastIndex, reorder.dragged == key,
                Modifier.reorderHandle(reorder, key))

            DownloadQueueItem(download, place, onAction, Modifier.reorderableItem(this, reorder, key))
        }
    }
}
