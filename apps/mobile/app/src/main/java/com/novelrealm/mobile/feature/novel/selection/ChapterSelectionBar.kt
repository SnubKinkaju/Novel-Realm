package com.novelrealm.mobile.feature.novel.selection

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.feature.novel.chapters.MenuEntry
import com.novelrealm.mobile.feature.novel.chapters.OverflowMenu
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction

/** Marking more chapters than this at once asks for a confirmation: the progress of each would be hard to restore. */
private const val BULK_CONFIRM_THRESHOLD = 15

private const val CLOSE_LABEL = "Quitter la sélection"
private const val MARK_READ_LABEL = "Marquer comme lus"
private const val MARK_UNREAD_LABEL = "Marquer comme non lus"
private const val REMOVE_BOOKMARKS_LABEL = "Retirer les signets"
private const val ADD_BOOKMARKS_LABEL = "Ajouter des signets"
private const val RANGE_HINT = "Appui long ailleurs pour tout prendre jusque-là"
private const val MORE_ACTIONS_LABEL = "Autres actions"
private const val MARK_UP_TO_HERE_LABEL = "Marquer les précédents comme lus"
private const val SELECT_ALL_LABEL = "Tout sélectionner"
private const val INVERT_LABEL = "Inverser la sélection"
private const val CONFIRM_LABEL = "Confirmer"
private const val CANCEL_LABEL = "Annuler"

private val BarMinHeight = 56.dp

data class SelectionSummary(
    val count: Int,
    val total: Int,
    val allBookmarked: Boolean,
)

@Composable
internal fun ChapterSelectionBar(
    summary: SelectionSummary,
    onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingRead by remember { mutableStateOf<Boolean?>(null) }

    SelectionBarRow(
        summary = summary,
        onAction = { action ->
            if (action is NovelDetailAction.MarkSelectedRead && summary.count > BULK_CONFIRM_THRESHOLD) {
                pendingRead = action.read
            } else {
                onAction(action)
            }
        },
        modifier = modifier,
    )

    pendingRead?.let { read ->
        BulkReadDialog(
            read = read,
            count = summary.count,
            onConfirm = {
                onAction(NovelDetailAction.MarkSelectedRead(read))
                pendingRead = null
            },
            onDismiss = { pendingRead = null },
        )
    }
}

@Composable
private fun SelectionBarRow(
    summary: SelectionSummary,
    onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .heightIn(min = BarMinHeight)
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Clear)) }) {
                Icon(Icons.Filled.Close, contentDescription = CLOSE_LABEL)
            }

            SelectionCounter(summary = summary, modifier = Modifier.weight(1f))
            IconButton(onClick = { onAction(NovelDetailAction.MarkSelectedRead(read = true)) }) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = MARK_READ_LABEL,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            IconButton(onClick = { onAction(NovelDetailAction.MarkSelectedRead(read = false)) }) {
                Icon(Icons.Filled.RemoveDone, contentDescription = MARK_UNREAD_LABEL)
            }

            BookmarkButton(
                allBookmarked = summary.allBookmarked,
                onSetBookmark = { bookmarked -> onAction(NovelDetailAction.BookmarkSelected(bookmarked)) },
            )

            SelectionOverflowMenu(onAction = onAction)
        }
    }
}

@Composable
private fun SelectionCounter(summary: SelectionSummary, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = "${summary.count} / ${summary.total}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )

        // The range gesture is announced nowhere else: the hint shows when it becomes useful, one chapter checked.
        if (summary.count == 1) {
            Text(
                text = RANGE_HINT,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BookmarkButton(allBookmarked: Boolean, onSetBookmark: (Boolean) -> Unit) {
    IconButton(onClick = { onSetBookmark(!allBookmarked) }) {
        Icon(
            if (allBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
            contentDescription = if (allBookmarked) REMOVE_BOOKMARKS_LABEL else ADD_BOOKMARKS_LABEL,
            tint = if (allBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The actions that do not fit in the bar: six icons in a row would crowd out the counter on a narrow screen. */
@Composable
private fun SelectionOverflowMenu(onAction: (NovelDetailAction) -> Unit) {
    OverflowMenu(contentDescription = MORE_ACTIONS_LABEL) { choose ->
        MenuEntry(
            label = MARK_UP_TO_HERE_LABEL,
            icon = Icons.Filled.DoneAll,
            onClick = { choose { onAction(NovelDetailAction.MarkReadUpToSelection) } },
        )

        HorizontalDivider()
        MenuEntry(
            label = SELECT_ALL_LABEL,
            icon = Icons.Filled.SelectAll,
            onClick = { choose { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll)) } },
        )

        MenuEntry(
            label = INVERT_LABEL,
            icon = Icons.Filled.Deselect,
            onClick = { choose { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Invert)) } },
        )
    }
}

@Composable
private fun BulkReadDialog(
    read: Boolean,
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val message = if (read) {
        "Marquer ces $count chapitres comme lus ?"
    } else {
        "Marquer ces $count chapitres comme non lus ?\nTa progression sur chacun sera perdue."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$count chapitres") },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(CONFIRM_LABEL) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(CANCEL_LABEL) }
        },
    )
}
