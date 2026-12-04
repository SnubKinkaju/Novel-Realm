package com.novelrealm.mobile.feature.library.header

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.ui.novel.ReadingStatus
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

private const val BADGE_LIMIT = 9

private val HeaderActionSize = 42.dp
private val HeaderIconSize = 20.dp
private val HeaderActionGap = 10.dp
private val BadgeSize = 18.dp
private val BadgeRing = 1.5.dp
private val BadgeFontSize = 9.sp

/** The bell's count belongs to the shell, which shows the same one on the Profile tab. */
@Composable
internal fun LibraryHeader(
    uiState: LibraryUiState,
    unreadNotifications: Long,
    onAction: (LibraryAction) -> Unit,
    onCreateShelf: () -> Unit,
) {
    val statusFilter = uiState.statusFilter
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
    ) {
        HeaderTitle(
            total = uiState.entries.size,
            activeStatus = ReadingStatus.fromId(statusFilter),
            modifier = Modifier.weight(1f),
        )

        BellAction(unreadCount = unreadNotifications, onOpen = { onAction(LibraryAction.OpenNotifications) })
        Spacer(Modifier.width(HeaderActionGap))
        StatusFilterButton(activeStatus = statusFilter, onSelect = { onAction(LibraryAction.FilterByStatus(it)) })
        Spacer(Modifier.width(HeaderActionGap))
        HeaderAction(
            icon = Icons.Filled.CreateNewFolder,
            contentDescription = "Créer une étagère",
            filled = true,
            onClick = onCreateShelf,
        )
    }
}

/** The active filter is recalled under the title: a filtered library otherwise looks empty for no visible reason. */
internal fun followedSummary(total: Int, activeStatus: ReadingStatus?): String = buildString {
    append(if (total <= 1) "$total roman suivi" else "$total romans suivis")

    if (activeStatus != null) append(" · ${activeStatus.label}")
}

@Composable
private fun HeaderTitle(total: Int, activeStatus: ReadingStatus?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = "Bibliothèque",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Text(
            text = followedSummary(total, activeStatus),
            style = MaterialTheme.typography.bodySmall,
            color = if (activeStatus != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * The badge sits over the top end of the disc, ringed with the background colour: a count beside the icon would move
 * the button at each change. Past nine it reads "9+", the exact number being on the screen it opens.
 */
@Composable
private fun BellAction(unreadCount: Long, onOpen: () -> Unit) {
    Box {
        HeaderAction(
            icon = Icons.Outlined.Notifications,
            contentDescription = "Notifications",
            filled = false,
            onClick = onOpen,
        )

        if (unreadCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(BadgeSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(BadgeRing)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    text = if (unreadCount > BADGE_LIMIT) "$BADGE_LIMIT+" else "$unreadCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = BadgeFontSize),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * [activeStatus] is a [ReadingStatus] id, null for every status. Touching the active status again clears the filter,
 * without going through "Tous les statuts".
 */
@Composable
private fun StatusFilterButton(activeStatus: String?, onSelect: (String?) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val select: (String?) -> Unit = { status ->
        menuOpen = false
        onSelect(status)
    }

    Box {
        HeaderAction(
            icon = if (activeStatus != null) Icons.Filled.FilterListOff else Icons.Filled.FilterList,
            contentDescription = "Filtrer par statut de lecture",
            filled = activeStatus != null,
            onClick = { menuOpen = true },
        )

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            StatusFilterItem(
                label = "Tous les statuts",
                icon = Icons.Filled.FilterListOff,
                selected = activeStatus == null,
                onClick = { select(null) },
            )

            HorizontalDivider()
            ReadingStatus.entries.forEach { status ->
                val active = status.id == activeStatus
                StatusFilterItem(
                    label = status.label,
                    icon = status.icon,
                    selected = active,
                    onClick = { select(if (active) null else status.id) },
                )
            }
        }
    }
}

@Composable
private fun StatusFilterItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) colors.primary else colors.onSurface,
            )
        },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = if (selected) colors.primary else colors.onSurfaceVariant)
        },
        trailingIcon = {
            if (selected) Icon(Icons.Filled.Check, contentDescription = "Filtre actif", tint = colors.primary)
        },
        onClick = onClick,
    )
}

/** The header actions share one round silhouette, so that commands of the same rank weigh the same. */
@Composable
private fun HeaderAction(
    icon: ImageVector,
    contentDescription: String,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (filled) colors.primary else colors.surfaceVariant,
        shape = CircleShape,
        modifier = Modifier.size(HeaderActionSize),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.clickable(onClick = onClick)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (filled) colors.onPrimary else colors.onSurfaceVariant,
                modifier = Modifier.size(HeaderIconSize),
            )
        }
    }
}
