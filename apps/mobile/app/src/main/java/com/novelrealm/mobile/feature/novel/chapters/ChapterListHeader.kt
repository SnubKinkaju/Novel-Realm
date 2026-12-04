package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

private const val SORT_NEWEST_FIRST_LABEL = "Trier du plus récent au plus ancien"
private const val SORT_OLDEST_FIRST_LABEL = "Trier du plus ancien au plus récent"
private const val CHAPTERS_ACTIONS_LABEL = "Actions sur les chapitres"
private const val MARK_ALL_READ_LABEL = "Tout marquer comme lu"
private const val MARK_ALL_UNREAD_LABEL = "Tout marquer comme non lu"
private const val SELECT_ALL_LABEL = "Tout sélectionner"

@Composable
internal fun ChapterListHeader(
    count: Int,
    ascending: Boolean,
    onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count <= 1) "$count chapitre" else "$count chapitres",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = { onAction(NovelDetailAction.ToggleSortOrder) }) {
            Icon(
                Icons.Filled.SwapVert,
                contentDescription = if (ascending) SORT_NEWEST_FIRST_LABEL else SORT_OLDEST_FIRST_LABEL,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ChapterListMenu(onAction = onAction)
    }
}

@Composable
private fun ChapterListMenu(onAction: (NovelDetailAction) -> Unit) {
    OverflowMenu(
        contentDescription = CHAPTERS_ACTIONS_LABEL,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
    ) { choose ->
        MenuEntry(
            label = MARK_ALL_READ_LABEL,
            icon = Icons.Filled.DoneAll,
            onClick = { choose { onAction(NovelDetailAction.MarkAllRead(read = true)) } },
        )

        MenuEntry(
            label = MARK_ALL_UNREAD_LABEL,
            icon = Icons.Filled.RemoveDone,
            onClick = { choose { onAction(NovelDetailAction.MarkAllRead(read = false)) } },
        )

        HorizontalDivider()
        MenuEntry(
            label = SELECT_ALL_LABEL,
            icon = Icons.Filled.SelectAll,
            onClick = { choose { onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll)) } },
        )
    }
}
