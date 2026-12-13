// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.download.queue

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadPhase
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.novel.chapterDisplayTitle

private const val PERCENT = 100f

/**
 * A row of the queue: its chapter, where it sits, which decides the moves its menu offers, whether a drag holds it, and
 * the [handle] that picks it up.
 */
internal data class QueueRowPlace(val first: Boolean, val last: Boolean, val dragged: Boolean,
    val handle: Modifier = Modifier)

/**
 * A chapter of the queue, as Mihon's DownloadQueueItem: a handle to drag it, the novel and the chapter, the progress,
 * and the menu of the moves and cancels of the chapter and of its whole series.
 */
@Composable
internal fun DownloadQueueItem(download: ChapterDownload, place: QueueRowPlace, onAction: (DownloadQueueAction) -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Surface(modifier, color = if (place.dragged) colors.surfaceContainerHigh else colors.background,
        shadowElevation = if (place.dragged) NrElevation.modal else NrElevation.flat) {
        Row(Modifier.padding(start = MaterialTheme.padding.small, end = MaterialTheme.padding.extraSmall),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.DragHandle, stringResource(R.string.download_queue_move_description),
                place.handle.padding(MaterialTheme.padding.small))
            Column(Modifier.weight(1f).padding(vertical = MaterialTheme.padding.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                QueueItemTitle(download)
                Text(download.chapterLabel.resolve(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall)
                DownloadProgress(download)
            }

            QueueItemMenu(download, place, onAction)
        }
    }
}

@Composable
private fun QueueItemTitle(download: ChapterDownload) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        Text(download.novelTitle, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium)

        val status = when {
            download.state == DownloadPhase.ERROR -> stringResource(R.string.download_queue_error_label)
            download.state == DownloadPhase.DOWNLOADING && download.progress > 0 -> "${download.progress} %"
            else -> null
        }

        status?.let {
            val color = if (download.state == DownloadPhase.ERROR) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant

            Text(it, color = color, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DownloadProgress(download: ChapterDownload) {
    val progress by animateFloatAsState(download.progress / PERCENT, label = "queue")
    val bar = Modifier.fillMaxWidth().padding(top = MaterialTheme.padding.extraSmall)

    if (download.state == DownloadPhase.DOWNLOADING && download.progress == 0) {
        LinearProgressIndicator(bar)
    } else {
        LinearProgressIndicator({ progress }, bar)
    }
}

@Composable
private fun QueueItemMenu(download: ChapterDownload, place: QueueRowPlace, onAction: (DownloadQueueAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val chapter = download.chapterId
    val novel = download.novelId
    val entries = buildList {
        if (!place.first) add(stringResource(R.string.download_queue_move_first_label) to
            DownloadQueueAction.Move(chapter, toTop = true))
        add(stringResource(R.string.download_queue_move_series_up_label) to
            DownloadQueueAction.MoveSeries(novel, toTop = true))

        if (!place.last) add(stringResource(R.string.download_queue_move_last_label) to
            DownloadQueueAction.Move(chapter, toTop = false))
        add(stringResource(R.string.download_queue_move_series_down_label) to
            DownloadQueueAction.MoveSeries(novel, toTop = false))
        add(stringResource(R.string.common_cancel) to DownloadQueueAction.Cancel(chapter))
        add(stringResource(R.string.download_queue_cancel_series_label) to DownloadQueueAction.CancelSeries(novel))
    }

    Box {
        IconButton({ expanded = true }) { Icon(Icons.Rounded.MoreVert,
            stringResource(R.string.common_more_options_description)) }
        DropdownMenu(expanded, { expanded = false }) {
            entries.forEach { (label, action) ->
                DropdownMenuItem({ Text(label) }, {
                    expanded = false
                    onAction(action)
                })
            }
        }
    }
}

private val ChapterDownload.chapterLabel: UiText
    get() = chapterDisplayTitle(chapterTitle, chapterNumber)
