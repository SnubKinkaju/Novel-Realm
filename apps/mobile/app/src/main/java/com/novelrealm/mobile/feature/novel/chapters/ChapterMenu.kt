package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction

private const val CHAPTER_ACTIONS_LABEL = "Actions du chapitre"
private const val MARK_READ_LABEL = "Marquer comme lu"
private const val MARK_UNREAD_LABEL = "Marquer comme non lu"
private const val ADD_BOOKMARK_LABEL = "Ajouter un signet"
private const val REMOVE_BOOKMARK_LABEL = "Retirer le signet"
private const val MARK_UP_TO_HERE_LABEL = "Marquer les précédents comme lus"

private const val MENU_ICON_ALPHA = 0.7f

@Composable
internal fun ChapterRowMenu(row: ChapterRowUiState, onAction: (NovelDetailAction) -> Unit) {
    val chapterId = row.chapter.id

    OverflowMenu(
        contentDescription = CHAPTER_ACTIONS_LABEL,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MENU_ICON_ALPHA),
    ) { choose ->
        MenuEntry(
            label = if (row.read) MARK_UNREAD_LABEL else MARK_READ_LABEL,
            icon = if (row.read) Icons.Outlined.CheckCircle else Icons.Filled.CheckCircle,
            onClick = { choose { onAction(NovelDetailAction.MarkChapterRead(chapterId, read = !row.read)) } },
        )

        MenuEntry(
            label = if (row.bookmarked) REMOVE_BOOKMARK_LABEL else ADD_BOOKMARK_LABEL,
            icon = if (row.bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
            onClick = { choose { onAction(NovelDetailAction.ToggleBookmark(chapterId)) } },
        )

        HorizontalDivider()
        MenuEntry(
            label = MARK_UP_TO_HERE_LABEL,
            icon = Icons.Filled.DoneAll,
            onClick = { choose { onAction(NovelDetailAction.MarkReadUpTo(chapterId)) } },
        )
    }
}

/** A "more" button and its menu. An entry runs its action through `choose`, which closes the menu first. */
@Composable
internal fun OverflowMenu(
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconTint: Color = LocalContentColor.current,
    content: @Composable (choose: (action: () -> Unit) -> Unit) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = contentDescription, tint = iconTint)
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            content { action ->
                menuOpen = false
                action()
            }
        }
    }
}

@Composable
internal fun MenuEntry(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
        modifier = modifier,
    )
}
