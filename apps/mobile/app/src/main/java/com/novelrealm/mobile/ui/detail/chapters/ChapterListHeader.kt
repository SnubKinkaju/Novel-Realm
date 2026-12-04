package com.novelrealm.mobile.ui.detail.chapters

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

private const val SORT_NEWEST_FIRST_LABEL = "Trier du plus récent au plus ancien"
private const val SORT_OLDEST_FIRST_LABEL = "Trier du plus ancien au plus récent"
private const val CHAPTERS_ACTIONS_LABEL = "Actions sur les chapitres"
private const val MARK_ALL_READ_LABEL = "Tout marquer comme lu"
private const val MARK_ALL_UNREAD_LABEL = "Tout marquer comme non lu"
private const val SELECT_ALL_LABEL = "Tout sélectionner"

data class ChapterListActions(
    val onToggleOrder: () -> Unit,
    val onMarkAllRead: (read: Boolean) -> Unit,
    val onSelectAll: () -> Unit,
)

@Composable
fun ChapterListHeader(
    count: Int,
    ascending: Boolean,
    actions: ChapterListActions,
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

        IconButton(onClick = actions.onToggleOrder) {
            Icon(
                Icons.Filled.SwapVert,
                contentDescription = if (ascending) SORT_NEWEST_FIRST_LABEL else SORT_OLDEST_FIRST_LABEL,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ChapterListMenu(actions = actions)
    }
}

@Composable
private fun ChapterListMenu(actions: ChapterListActions) {
    OverflowMenu(
        contentDescription = CHAPTERS_ACTIONS_LABEL,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
    ) { choose ->
        MenuEntry(
            label = MARK_ALL_READ_LABEL,
            icon = Icons.Filled.DoneAll,
            onClick = { choose { actions.onMarkAllRead(true) } },
        )

        MenuEntry(
            label = MARK_ALL_UNREAD_LABEL,
            icon = Icons.Filled.RemoveDone,
            onClick = { choose { actions.onMarkAllRead(false) } },
        )

        HorizontalDivider()
        MenuEntry(SELECT_ALL_LABEL, Icons.Filled.SelectAll, onClick = { choose(actions.onSelectAll) })
    }
}
