// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.core.ui.download

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgressRing
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrNovelGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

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
        ChapterDownloadPhase.NOT_DOWNLOADED, ChapterDownloadPhase.ERROR -> {
            val error = indication.state == ChapterDownloadPhase.ERROR
            val start = { onTap(ChapterDownloadTap.START) }
            val hold = { onTap(if (error) ChapterDownloadTap.START else ChapterDownloadTap.START_NOW) }
            val actions = NrPressActions(stringResource(R.string.common_download), start,
                stringResource(if (error) R.string.common_download else R.string.ui_download_now_label), hold)

            IndicatorBox(enabled, actions, modifier) {
                val colors = MaterialTheme.colorScheme

                if (error) {
                    NrIcon(NrIconSpec(Icons.Rounded.ErrorOutline, stringResource(R.string.ui_download_failed_state),
                        NrNovelGeometry.downloadIcon), tint = colors.error)
                } else {
                    NrIcon(NrIconSpec(Icons.Outlined.ArrowCircleDown, stringResource(R.string.common_download),
                        NrNovelGeometry.downloadIcon), Modifier.alpha(SECONDARY_ALPHA), colors.onSurfaceVariant)
                }
            }
        }
        ChapterDownloadPhase.QUEUED, ChapterDownloadPhase.DOWNLOADING ->
            DownloadingIndicator(indication, enabled, onTap, modifier)
        ChapterDownloadPhase.DOWNLOADED -> DownloadedIndicator(enabled, onTap, modifier)
    }
}

@Composable
private fun DownloadingIndicator(indication: ChapterDownloadIndication, enabled: Boolean,
    onTap: (ChapterDownloadTap) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember(enabled) { mutableStateOf(false) }
    val cancel = { onTap(ChapterDownloadTap.CANCEL) }
    val cancelLabel = stringResource(R.string.common_cancel)
    val clicks = NrPressActions(stringResource(R.string.common_more_options_description), { menu = true },
        cancelLabel, cancel)
    val items = listOf(
        NrMenuItemSpec(stringResource(R.string.ui_download_now_label), { onTap(ChapterDownloadTap.START_NOW) }),
        NrMenuItemSpec(cancelLabel, cancel),
    )

    NrMenu(NrMenuSpec(menu, items), { menu = false }, modifier) {
        IndicatorBox(enabled, clicks) { DownloadRing(indication) }
    }
}

@Composable
private fun DownloadRing(indication: ChapterDownloadIndication) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = Modifier.size(NrSize.iconAction)
    val queued = indication.state == ChapterDownloadPhase.QUEUED
    val label = stringResource(if (queued) R.string.ui_download_queued_state else R.string.app_update_downloading_state)

    if (queued) {
        // A still ring means waiting. Announcing 100 percent would imply completion.
        NrProgressRing(1f, ring.clearAndSetSemantics {}, color)
    } else {
        NrProgressRing(if (indication.progress > 0) indication.progress / PERCENT else null, ring, color)
    }

    NrIcon(NrIconSpec(Icons.Rounded.ArrowDownward, label, NrNovelGeometry.downloadArrow), tint = color)
}

@Composable
private fun DownloadedIndicator(enabled: Boolean, onTap: (ChapterDownloadTap) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember(enabled) { mutableStateOf(false) }
    val open = { menu = true }
    val label = stringResource(R.string.common_more_options_description)
    val delete = NrMenuItemSpec(stringResource(R.string.common_delete), { onTap(ChapterDownloadTap.DELETE) },
        destructive = true)

    NrMenu(NrMenuSpec(menu, listOf(delete)), { menu = false }, modifier) {
        IndicatorBox(enabled, NrPressActions(label, open, label, open)) {
            NrIcon(NrIconSpec(Icons.Filled.CheckCircle, stringResource(R.string.ui_download_complete_state),
                NrNovelGeometry.downloadIcon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IndicatorBox(enabled: Boolean, actions: NrPressActions, modifier: Modifier = Modifier,
    content: @Composable () -> Unit) {
    val target = modifier.size(NrSize.touch).clip(NrShape.circle)

    Box(if (enabled) target.nrPress(actions) else target, contentAlignment = Alignment.Center) {
        content()
    }
}
