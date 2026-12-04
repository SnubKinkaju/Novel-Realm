package com.novelrealm.mobile.core.designsystem.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val MAX_BADGE_SHOWN = 99L
private const val CHEVRON_ALPHA = 0.6f
private const val SUBTITLE_MAX_LINES = 2
private val BADGE_MIN_SIZE = 20.dp

@Immutable
data class SettingsLabel(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
)

/**
 * How a settings row looks. [destructive] turns it red for an irreversible action; [badge] counts what is new behind
 * the row, and shows nothing at 0.
 */
@Immutable
data class SettingsRowOptions(
    val tint: Color? = null,
    val destructive: Boolean = false,
    val showChevron: Boolean = true,
    val badge: Long = 0,
)

private fun badgeLabel(count: Long): String = if (count > MAX_BADGE_SHOWN) "$MAX_BADGE_SHOWN+" else "$count"

@Composable
fun SettingsRow(
    label: SettingsLabel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    options: SettingsRowOptions = SettingsRowOptions(),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        IconTile(icon = label.icon, tint = rowAccent(options))
        Spacer(Modifier.width(16.dp))
        RowTexts(label = label, options = options, modifier = Modifier.weight(1f))

        if (options.badge > 0) {
            CountBadge(options.badge)
        }

        if (options.showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = CHEVRON_ALPHA),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
@ReadOnlyComposable
private fun rowAccent(options: SettingsRowOptions): Color = when {
    options.destructive -> MaterialTheme.colorScheme.error
    options.tint != null -> options.tint
    else -> MaterialTheme.colorScheme.primary
}

@Composable
private fun RowTexts(label: SettingsLabel, options: SettingsRowOptions, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (options.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )

        label.subtitle?.let { subtitle ->
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = SUBTITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CountBadge(count: Long) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(start = 8.dp)
            .defaultMinSize(minWidth = BADGE_MIN_SIZE, minHeight = BADGE_MIN_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text = badgeLabel(count),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onError,
            maxLines = 1,
        )
    }
}
