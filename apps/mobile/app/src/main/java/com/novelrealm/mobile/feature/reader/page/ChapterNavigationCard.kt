package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction

private val CardShape = RoundedCornerShape(16.dp)

private const val TITLE_MAX_LINES = 2

private enum class ChapterDirection(
    val label: String,
    val arrow: ImageVector,
    val arrowAlpha: Float,
    val alignment: Alignment.Horizontal,
    val textAlign: TextAlign,
) {
    PREVIOUS(
        label = "CHAPITRE PRÉCÉDENT",
        arrow = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
        arrowAlpha = 0.8f,
        alignment = Alignment.Start,
        textAlign = TextAlign.Start,
    ),
    NEXT(
        label = "CHAPITRE SUIVANT",
        arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        arrowAlpha = 0.9f,
        alignment = Alignment.End,
        textAlign = TextAlign.End,
    ),
}

private data class CardLook(val container: Color, val content: Color, val border: Modifier)

@Composable
internal fun ColumnScope.ChapterNavigation(
    content: ChapterPageContent,
    onAction: (ReaderAction) -> Unit,
    inset: Dp,
) {
    val previous = content.previous
    val next = content.next
    val foreground = content.display.style.foreground

    if (previous == null && next == null) return

    Spacer(Modifier.height(22.dp))
    Column(modifier = Modifier.padding(horizontal = inset)) {
        if (previous != null) {
            ChapterNavigationCard(previous, ChapterDirection.PREVIOUS, foreground) {
                onAction(ReaderAction.OpenPrevious)
            }
        }

        if (previous != null && next != null) Spacer(Modifier.height(10.dp))

        if (next != null) {
            ChapterNavigationCard(next, ChapterDirection.NEXT, foreground) { onAction(ReaderAction.OpenNext) }
        }
    }
}

/**
 * The next chapter is filled, being the expected action, and the previous one only outlined: the two read apart at a
 * glance.
 */
@Composable
private fun ChapterNavigationCard(
    chapter: ChapterResponse,
    direction: ChapterDirection,
    foreground: Color,
    onClick: () -> Unit,
) {
    val look = cardLook(direction, foreground)

    Surface(color = look.container, shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .then(look.border)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            when (direction) {
                ChapterDirection.PREVIOUS -> {
                    CardArrow(direction = direction, tint = look.content)
                    Spacer(Modifier.width(8.dp))
                    CardTitle(chapter, direction, look.content, Modifier.weight(1f))
                }
                ChapterDirection.NEXT -> {
                    CardTitle(chapter, direction, look.content, Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    CardArrow(direction = direction, tint = look.content)
                }
            }
        }
    }
}

/** The outline takes the colour of the reader's text: on a sepia or OLED page a Material border would clash. */
@Composable
private fun cardLook(direction: ChapterDirection, foreground: Color): CardLook =
    when (direction) {
        ChapterDirection.NEXT -> CardLook(
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary,
            border = Modifier,
        )
        ChapterDirection.PREVIOUS -> CardLook(
            container = Color.Transparent,
            content = foreground,
            border = Modifier.border(width = 1.dp, color = foreground.copy(alpha = 0.22f), shape = CardShape),
        )
    }

@Composable
private fun CardArrow(direction: ChapterDirection, tint: Color) {
    Icon(
        direction.arrow,
        contentDescription = null,
        tint = tint.copy(alpha = direction.arrowAlpha),
        modifier = Modifier.size(22.dp),
    )
}

@Composable
private fun CardTitle(
    chapter: ChapterResponse,
    direction: ChapterDirection,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = direction.alignment) {
        Text(
            text = direction.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = color.copy(alpha = 0.7f),
        )

        Spacer(Modifier.height(3.dp))
        Text(
            text = chapter.displayTitle,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            textAlign = direction.textAlign,
        )
    }
}
