package com.novelrealm.mobile.feature.inbox.overview

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.feature.inbox.feed.ScreenPadding

private const val BADGE_LIMIT = 9
private const val SWITCH_ALPHA = 0.45f

private val BadgeMinSize = 18.dp
private val BadgeFontSize = 10.sp

internal enum class InboxTab { Alerts, Mine }

/**
 * A two position switch rather than underlined tabs: on a page that will only ever have two, a filled segment says
 * "you are here" better than a 2 dp line, and the finger aims at a surface rather than a line.
 */
@Composable
internal fun InboxTabs(selected: InboxTab, unreadCount: Long, onSelect: (InboxTab) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = SWITCH_ALPHA),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 12.dp),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            TabSegment(label = "Reçues", badge = unreadCount, selected = selected == InboxTab.Alerts) {
                onSelect(InboxTab.Alerts)
            }

            TabSegment(label = "Mes commentaires", badge = 0, selected = selected == InboxTab.Mine) {
                onSelect(InboxTab.Mine)
            }
        }
    }
}

@Composable
private fun RowScope.TabSegment(
    label: String,
    badge: Long,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.surface else Color.Transparent,
        label = "segment-bg",
    )

    val content by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
        label = "segment-fg",
    )

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = content,
            maxLines = 1,
        )

        if (badge > 0) {
            Spacer(Modifier.width(6.dp))
            CountBadge(count = badge)
        }
    }
}

@Composable
private fun CountBadge(count: Long) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = BadgeMinSize, minHeight = BadgeMinSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 5.dp),
    ) {
        Text(
            text = if (count > BADGE_LIMIT) "$BADGE_LIMIT+" else count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontSize = BadgeFontSize,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
