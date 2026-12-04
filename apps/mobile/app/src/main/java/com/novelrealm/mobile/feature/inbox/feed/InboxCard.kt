package com.novelrealm.mobile.feature.inbox.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val PILL_PERCENT = 50
private const val HIGHLIGHT_FILL_ALPHA = 0.06f
private const val HIGHLIGHT_BORDER_ALPHA = 0.45f
private const val BORDER_ALPHA = 0.35f
private const val QUOTE_RAIL_ALPHA = 0.45f
private const val META_ALPHA = 0.75f
private const val PILL_ALPHA = 0.9f
private const val META_SEPARATOR = "  ·  "
private const val QUOTE_MAX_LINES = 2

internal val ScreenPadding = 16.dp
private val CardShape = RoundedCornerShape(18.dp)
private val CardPadding = 14.dp
private val RailHeight = 30.dp
private val PillIconSize = 11.dp
private val PillFontSize = 10.sp

/**
 * The one card of both tabs: a fill a little lighter than the screen and a one pixel border, since on the near black of
 * the dark theme the fill alone does not detach the card and the border alone hollows it. Highlighted (unread), it
 * takes the accent on its rim rather than its middle, so as not to darken its text.
 */
@Composable
internal fun InboxCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val border = if (highlighted) {
        accent.copy(alpha = HIGHLIGHT_BORDER_ALPHA)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = BORDER_ALPHA)
    }

    Surface(
        color = if (highlighted) accent.copy(alpha = HIGHLIGHT_FILL_ALPHA) else MaterialTheme.colorScheme.surface,
        shape = CardShape,
        border = BorderStroke(width = 1.dp, color = border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .clip(CardShape)
                .clickable(onClick = onClick)
                .padding(CardPadding),
            content = content,
        )
    }
}

@Composable
internal fun QuoteRail(text: String, modifier: Modifier = Modifier, italic: Boolean = false) {
    Row(modifier = modifier) {
        Box(
            modifier = Modifier
                .padding(vertical = 1.dp)
                .width(3.dp)
                .height(RailHeight)
                .clip(RoundedCornerShape(PILL_PERCENT))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = QUOTE_RAIL_ALPHA)),
        )

        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = QUOTE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MetaLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = META_ALPHA),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** The text of a [MetaLine]: its parts that are neither null nor empty, apart. */
internal fun metaText(vararg parts: String?): String =
    parts.filterNotNull().filter { it.isNotEmpty() }.joinToString(META_SEPARATOR)

@Composable
internal fun TinyPill(label: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(PILL_PERCENT))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = PILL_ALPHA))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(PillIconSize),
        )

        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = PillFontSize,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
