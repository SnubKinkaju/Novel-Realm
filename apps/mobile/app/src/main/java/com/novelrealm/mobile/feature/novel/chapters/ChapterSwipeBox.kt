// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.chapters

import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCommand
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeSpec
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.download.ChapterDownloadRequest
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import kotlin.math.abs

@Composable
internal fun ChapterSwipeBox(row: ChapterRowUiState, onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier) {
    val download: (ChapterDownloadTap) -> Unit = { tap ->
        onAction(NovelDetailAction.Download(ChapterDownloadRequest.Row(row.chapter.id, tap)))
    }

    if (row.selectionActive || row.swipes == ChapterSwipeMode.DISABLED) {
        Box(modifier) { ChapterLine(row, download) }

        return
    }

    val read = row.readCommand(onAction)
    val bookmark = row.bookmarkCommand(onAction)
    val reversed = row.swipes == ChapterSwipeMode.REVERSED
    val start = if (reversed) bookmark else read
    val end = if (reversed) read else bookmark
    val spec = NrSwipeSpec(row.chapter.id, start, end, activationDistance = 56.dp,
        background = { swipe, offset, threshold -> SwipeBackground(swipe, offset, threshold) })
    NrSwipeRow(spec, modifier) { ChapterLine(row, download) }
}

@Composable
private fun BoxScope.SwipeBackground(spec: NrSwipeSpec, offset: Float, threshold: Float) {
    if (offset == 0f) return

    val towardEnd = offset > 0f
    val command = if (towardEnd) spec.start else spec.end
    val colors = MaterialTheme.colorScheme
    val color = if (abs(offset) >= threshold) colors.primaryContainer else colors.surfaceContainerLowest
    Box(Modifier.matchParentSize().background(color).padding(horizontal = 16.dp),
        contentAlignment = if (towardEnd) Alignment.CenterStart else Alignment.CenterEnd) {
        command?.let { Icon(it.icon, null, tint = colors.onPrimaryContainer) }
    }
}

private fun ChapterRowUiState.readCommand(onAction: (NovelDetailAction) -> Unit) =
    NrSwipeCommand(if (read) "Marquer non lu" else "Marquer lu",
        if (read) Icons.Outlined.RemoveDone else Icons.Outlined.Check) {
        onAction(NovelDetailAction.MarkChapterRead(chapter.id, !read))
    }

private fun ChapterRowUiState.bookmarkCommand(onAction: (NovelDetailAction) -> Unit) =
    NrSwipeCommand(if (bookmarked) "Retirer le signet" else "Ajouter un signet",
        if (bookmarked) Icons.Outlined.BookmarkRemove else Icons.Outlined.BookmarkAdd) {
        onAction(NovelDetailAction.ToggleBookmark(chapter.id))
    }
