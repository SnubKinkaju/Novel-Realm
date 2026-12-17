// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/download/DownloadQueueScreen.kt.
// Modified for Novel Realm: on the design kit's bars and floating button; the wait for the network or Wi-Fi is a line
// above the list, which opens the settings that lift it; the sort applies to the whole queue.
package com.novelrealm.mobile.feature.download.queue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.download.queue.DownloadWarning
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.badge.Pill
import com.novelrealm.mobile.core.designsystem.button.FloatingButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

@Composable
fun DownloadQueueScreen(navigation: DownloadQueueNavigation, modifier: Modifier = Modifier,
    viewModel: DownloadQueueViewModel = viewModel(factory = DownloadQueueViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    DownloadQueueContent(state, navigation, viewModel::onAction, modifier)
}

@Composable
private fun DownloadQueueContent(state: DownloadQueueUiState, navigation: DownloadQueueNavigation,
    onAction: (DownloadQueueAction) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        AppBar(titleContent = { QueueTitle(state.rows.size) }, options = AppBarOptions(
            navigateUp = navigation.onBack, scrollBehavior = scroll, actions = {
                if (!state.isEmpty) {
                    SortMenu(onAction)
                    CancelMenu(onAction)
                }
            }))
    }, floatingActionButton = { PauseButton(state, list, onAction) })) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.waiting?.takeIf { !state.isEmpty }?.let { WaitingNotice(it, navigation.onSettings) }

            if (state.isEmpty) {
                EmptyScreen(stringResource(R.string.download_queue_empty))
            } else {
                DownloadQueueList(state.rows, list, onAction)
            }
        }
    }
}

@Composable
private fun QueueTitle(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NrText(NrTextRole.Inherit, stringResource(R.string.download_queue_title), Modifier.weight(1f, fill = false),
            NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis))

        if (count > 0) Pill("$count", style = MaterialTheme.typography.titleSmall)
    }
}

/** Mihon's sort menu: by upload date, newest or oldest first, or by chapter number, ascending or descending. */
@Composable
private fun SortMenu(onAction: (DownloadQueueAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val sort = { order: QueueSort ->
        expanded = false
        onAction(DownloadQueueAction.Sort(order))
    }

    val date = stringResource(R.string.download_queue_sort_date_label)
    val number = stringResource(R.string.download_queue_sort_chapter_label)

    NrMenu(NrMenuSpec(expanded, listOf(
        NrMenuItemSpec("$date · ${stringResource(R.string.download_queue_newest_label)}", { sort(QueueSort.NEWEST) }),
        NrMenuItemSpec("$date · ${stringResource(R.string.download_queue_oldest_label)}", { sort(QueueSort.OLDEST) }),
        NrMenuItemSpec("$number · ${stringResource(R.string.download_queue_ascending_label)}",
            { sort(QueueSort.NUMBER_ASCENDING) }),
        NrMenuItemSpec("$number · ${stringResource(R.string.download_queue_descending_label)}",
            { sort(QueueSort.NUMBER_DESCENDING) }),
    )), { expanded = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.download_queue_sort_description),
            Icons.AutoMirrored.Rounded.Sort), { expanded = true })
    }
}

/** Mihon's overflow, which cancels everything. */
@Composable
private fun CancelMenu(onAction: (DownloadQueueAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    NrMenu(NrMenuSpec(expanded, listOf(
        NrMenuItemSpec(stringResource(R.string.download_queue_cancel_all_label), {
            expanded = false
            onAction(DownloadQueueAction.CancelAll)
        }, destructive = true),
    )), { expanded = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(R.string.common_more_options_description), Icons.Rounded.MoreVert),
            { expanded = true })
    }
}

@Composable
private fun PauseButton(state: DownloadQueueUiState, list: LazyListState, onAction: (DownloadQueueAction) -> Unit) {
    val action = if (state.running) {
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
private fun WaitingNotice(reason: DownloadWarning, onSettings: () -> Unit) {
    val text = when (reason) {
        DownloadWarning.NO_WIFI -> stringResource(R.string.download_queue_wait_wifi)
        DownloadWarning.NO_NETWORK, DownloadWarning.LARGE_QUEUE -> stringResource(R.string.download_queue_wait_network)
    }

    Row(Modifier.fillMaxWidth().clickable(enabled = reason == DownloadWarning.NO_WIFI, onClick = onSettings)
        .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically) {
        NrIcon(NrIconSpec(Icons.Rounded.WifiOff, null), Modifier.padding(end = MaterialTheme.padding.medium),
            tint = MaterialTheme.colorScheme.error)
        NrText(NrTextRole.Secondary, text,
            options = NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant))
    }
}
