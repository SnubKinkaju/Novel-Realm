package com.novelrealm.mobile.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.ui.novel.CoverFrame
import com.novelrealm.mobile.ui.novel.NovelCover
import com.novelrealm.mobile.ui.selection.selectionStyle

private const val HANDLE_ALPHA = 0.3f
private const val PILL_PERCENT = 50
private const val SUBTITLE_SEPARATOR = " · "

private val SheetCorner = 24.dp
private val HandleWidth = 36.dp
private val HandleHeight = 4.dp
private val CoverWidth = 44.dp
private val ChipIconSize = 15.dp
private val TileIconSize = 21.dp

internal data class NovelSheet(val novel: NovelDto, val unreadCount: Long, val shelves: List<CategoryDto>)

/** What the sheet does with its novel. Filing on a shelf keeps the sheet open, to file on several in a row. */
internal data class NovelSheetActions(
    val onToggleShelf: (novel: NovelDto, shelfId: Long) -> Unit,
    val onCreateShelf: (NovelDto) -> Unit,
    val onMarkAllRead: (NovelDto) -> Unit,
    val onOpen: (NovelDto) -> Unit,
    val onRemove: (NovelDto) -> Unit,
)

/**
 * Compact by design: the shelves are chips on one scrolling line and the actions three tiles side by side, so the
 * sheet keeps to a third of the screen whatever the number of shelves. The reading status is set on the novel page.
 */
@Composable
internal fun NovelActionsSheet(sheet: NovelSheet, actions: NovelSheetActions, modifier: Modifier = Modifier) {
    val novel = sheet.novel
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
        tonalElevation = 6.dp,
        shadowElevation = 16.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        // No navigation bar padding: the tab already lives above the bottom bar, which accounts for the system bar.
        Column(modifier = Modifier.padding(bottom = 18.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 10.dp)
                    .size(width = HandleWidth, height = HandleHeight)
                    .clip(RoundedCornerShape(PILL_PERCENT))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
            )

            SheetHeader(novel = novel, unreadCount = sheet.unreadCount)
            ShelfChips(
                novelId = novel.id,
                shelves = sheet.shelves,
                onToggle = { shelfId -> actions.onToggleShelf(novel, shelfId) },
                onCreate = { actions.onCreateShelf(novel) },
            )

            Spacer(Modifier.height(20.dp))
            NovelActionTiles(novel = novel, actions = actions)
        }
    }
}

internal fun novelSubtitle(novel: NovelDto, unreadCount: Long): String =
    listOfNotNull(
        novel.author?.takeIf { it.isNotBlank() },
        if (unreadCount > 0) "$unreadCount non lus" else null,
    ).joinToString(SUBTITLE_SEPARATOR).ifEmpty { "À jour" }

/** The cover settles which novel an imprecise long press chose, which the title alone did not always do. */
@Composable
private fun SheetHeader(novel: NovelDto, unreadCount: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp),
    ) {
        NovelCover(
            coverUrl = novel.coverImageUrl,
            contentDescription = null,
            modifier = Modifier.width(CoverWidth),
            frame = CoverFrame(shape = RoundedCornerShape(8.dp)),
        )

        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = novel.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(3.dp))
            Text(
                text = novelSubtitle(novel, unreadCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One scrolling line rather than a line per shelf: the height of the sheet does not depend on the shelves. */
@Composable
private fun ShelfChips(
    novelId: Long,
    shelves: List<CategoryDto>,
    onToggle: (Long) -> Unit,
    onCreate: () -> Unit,
) {
    Column {
        Text(
            text = "Étagères".uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 22.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            shelves.forEach { shelf ->
                ShelfChip(
                    label = shelf.name,
                    active = shelf.novels.any { it.id == novelId },
                    onClick = { onToggle(shelf.id) },
                )
            }

            ShelfChip(label = "Nouvelle", active = false, onClick = onCreate, isNew = true)
        }
    }
}

@Composable
private fun ShelfChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    isNew: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    val style = selectionStyle(active)
    val icon = when {
        isNew -> Icons.Filled.CreateNewFolder
        active -> Icons.Filled.Folder
        else -> Icons.Outlined.Folder
    }

    Surface(color = style.container, shape = shape, modifier = Modifier.border(1.dp, style.border, shape)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Icon(icon, contentDescription = null, tint = style.content, modifier = Modifier.size(ChipIconSize))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = style.content,
                maxLines = 1,
            )
        }
    }
}

private enum class TileTone { PLAIN, DESTRUCTIVE, ARMED }

private data class SheetTile(val icon: ImageVector, val label: String, val tone: TileTone = TileTone.PLAIN)

/**
 * Removing also takes the novel off its shelves, so it asks for a second tap, where filing is undone in one gesture.
 * The armed label and the line under it say what goes with it.
 */
@Composable
private fun NovelActionTiles(novel: NovelDto, actions: NovelSheetActions) {
    var confirmRemove by remember(novel.id) { mutableStateOf(false) }
    val removeTile = if (confirmRemove) {
        SheetTile(Icons.Filled.HeartBroken, "Sûr ?", TileTone.ARMED)
    } else {
        SheetTile(Icons.Filled.HeartBroken, "Retirer", TileTone.DESTRUCTIVE)
    }

    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(
                tile = SheetTile(Icons.Filled.DoneAll, "Tout lu"),
                onClick = { actions.onMarkAllRead(novel) },
                modifier = Modifier.weight(1f),
            )

            ActionTile(
                tile = SheetTile(Icons.AutoMirrored.Filled.OpenInNew, "Fiche"),
                onClick = { actions.onOpen(novel) },
                modifier = Modifier.weight(1f),
            )

            ActionTile(
                tile = removeTile,
                onClick = { if (confirmRemove) actions.onRemove(novel) else confirmRemove = true },
                modifier = Modifier.weight(1f),
            )
        }

        if (confirmRemove) {
            Text(
                text = "Le roman quittera aussi ses étagères.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ActionTile(tile: SheetTile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val container = if (tile.tone == TileTone.ARMED) colors.error else colors.surfaceVariant
    val content = when (tile.tone) {
        TileTone.ARMED -> colors.onError
        TileTone.DESTRUCTIVE -> colors.error
        TileTone.PLAIN -> colors.onSurfaceVariant
    }

    Surface(color = container, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp, horizontal = 6.dp),
        ) {
            Icon(tile.icon, contentDescription = null, tint = content, modifier = Modifier.size(TileIconSize))
            Spacer(Modifier.height(6.dp))
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
