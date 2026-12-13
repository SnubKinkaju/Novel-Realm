// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.core.ui.download

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics

private val StateLayerSize = 40.dp
private val IndicatorSize = 26.dp
private val IndicatorPadding = 1.dp
private val ArrowSize = 14.dp
private val StrokeWidth = 2.dp
private const val TRACK_ALPHA = 0.25f
private const val SECONDARY_ALPHA = 0.78f
private const val PERCENT = 100f

/** Where a chapter stands for its indicator, as Mihon's Download.State. */
enum class ChapterDownloadPhase { NOT_DOWNLOADED, QUEUED, DOWNLOADING, DOWNLOADED, ERROR }

/** What the indicator of a chapter shows: its state, and its progress from 0 to 100 while it downloads. */
data class ChapterDownloadIndication(val state: ChapterDownloadPhase, val progress: Int = 0)

/** A tap on the download indicator of a chapter, as Mihon's ChapterDownloadAction. */
enum class ChapterDownloadTap { START, START_NOW, CANCEL, DELETE }

/**
 * The download of a chapter at the end of its row, as Mihon's ChapterDownloadIndicator: an outlined arrow to start it,
 * a ring while it waits or downloads, a filled check once on the device. A tap starts it, or opens a small menu to
 * cancel or delete; a long press downloads it first, or cancels it.
 */
@Composable
fun ChapterDownloadIndicator(indication: ChapterDownloadIndication, enabled: Boolean,
    onTap: (ChapterDownloadTap) -> Unit, modifier: Modifier = Modifier) {
    when (indication.state) {
        ChapterDownloadPhase.NOT_DOWNLOADED -> IndicatorBox(IndicatorClicks(enabled,
            { onTap(ChapterDownloadTap.START) }, { onTap(ChapterDownloadTap.START_NOW) }), modifier) {
            Icon(Icons.Outlined.ArrowCircleDown, stringResource(R.string.common_download),
                Modifier.size(IndicatorSize).alpha(SECONDARY_ALPHA),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ChapterDownloadPhase.QUEUED, ChapterDownloadPhase.DOWNLOADING ->
            DownloadingIndicator(indication, enabled, onTap, modifier)
        ChapterDownloadPhase.DOWNLOADED -> DownloadedIndicator(enabled, onTap, modifier)
        ChapterDownloadPhase.ERROR -> IndicatorBox(IndicatorClicks(enabled, { onTap(ChapterDownloadTap.START) },
            { onTap(ChapterDownloadTap.START) }), modifier) {
            Icon(Icons.Rounded.ErrorOutline, stringResource(R.string.ui_download_failed_state),
                Modifier.size(IndicatorSize),
                tint = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun DownloadingIndicator(indication: ChapterDownloadIndication, enabled: Boolean,
    onTap: (ChapterDownloadTap) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val clicks = IndicatorClicks(enabled, { menu = true }, { onTap(ChapterDownloadTap.CANCEL) })

    IndicatorBox(clicks, modifier) {
        DownloadRing(indication, color)
        Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(ArrowSize), tint = color)
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.ui_download_now_label)) }, {
                menu = false
                onTap(ChapterDownloadTap.START_NOW)
            })

            DropdownMenuItem({ Text(stringResource(R.string.common_cancel)) }, {
                menu = false
                onTap(ChapterDownloadTap.CANCEL)
            })
        }
    }
}

/** A queued chapter holds a still ring, as Mihon's waits without waving; one downloading spins until its size shows. */
@Composable
private fun DownloadRing(indication: ChapterDownloadIndication, color: Color) {
    val ring = Modifier.size(IndicatorSize).padding(IndicatorPadding)

    when {
        indication.state == ChapterDownloadPhase.QUEUED ->
            CircularProgressIndicator({ 1f }, ring, color, StrokeWidth, Color.Transparent, StrokeCap.Round)
        indication.progress == 0 ->
            CircularProgressIndicator(ring, color, StrokeWidth, Color.Transparent, StrokeCap.Round)
        else -> {
            val progress by animateFloatAsState(indication.progress / PERCENT, label = "download")

            CircularProgressIndicator({ progress }, ring, color, StrokeWidth, color.copy(alpha = TRACK_ALPHA),
                StrokeCap.Round)
        }
    }
}

@Composable
private fun DownloadedIndicator(enabled: Boolean, onTap: (ChapterDownloadTap) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }

    IndicatorBox(IndicatorClicks(enabled, { menu = true }, { menu = true }), modifier) {
        Icon(Icons.Filled.CheckCircle, stringResource(R.string.ui_download_complete_state),
            Modifier.size(IndicatorSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.common_delete)) }, {
                menu = false
                onTap(ChapterDownloadTap.DELETE)
            })
        }
    }
}

private class IndicatorClicks(val enabled: Boolean, val onClick: () -> Unit, val onLongClick: () -> Unit)

@Composable
private fun IndicatorBox(clicks: IndicatorClicks, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptics = rememberNrHaptics()

    Box(modifier.size(StateLayerSize).combinedClickable(enabled = clicks.enabled, role = Role.Button,
        interactionSource = null, indication = ripple(bounded = false, radius = StateLayerSize / 2),
        onLongClick = {
            haptics.longPress()
            clicks.onLongClick()
        }, onClick = clicks.onClick), contentAlignment = Alignment.Center) {
        content()
    }
}
