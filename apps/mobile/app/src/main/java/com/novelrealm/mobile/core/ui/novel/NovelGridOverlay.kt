package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val MAX_UNREAD_SHOWN = 999L

private const val SHADE_START = 0.32f
private const val SHADE_MIDDLE = 0.68f
private const val SHADE_MIDDLE_ARGB = 0x8A000000
private const val SHADE_END_ARGB = 0xF2000000
private const val TITLE_SHADOW_ARGB = 0xCC000000
private const val TITLE_SHADOW_BLUR = 6f
private const val TITLE_LINE_HEIGHT_FACTOR = 1.2f
private const val TITLE_MAX_LINES = 2
private const val AUTHOR_ALPHA = 0.7f
private const val STATUS_PILL_ALPHA = 0.85f

private const val HEART_BACKDROP_ARGB = 0xB3000000
private val ACTIONABLE_HEART_TILE = 32.dp
private val ACTIONABLE_HEART_ICON = 17.dp
private val MARKER_HEART_TILE = 22.dp
private val MARKER_HEART_ICON = 13.dp

private const val PROGRESS_TRACK_ALPHA = 0.25f

internal fun unreadCountLabel(count: Long): String =
    if (count > MAX_UNREAD_SHOWN) "$MAX_UNREAD_SHOWN+" else "$count"

/** Nothing read and everything read both teach nothing: the progress bar only shows a fraction in between. */
internal fun partialReadFraction(readFraction: Float?): Float? = readFraction?.takeIf { it > 0f && it < 1f }

internal fun libraryHeartDescription(inLibrary: Boolean, actionable: Boolean): String = when {
    !actionable -> "Déjà dans ta bibliothèque"
    inLibrary -> "Retirer de ta bibliothèque"
    else -> "Ajouter à ta bibliothèque"
}

/** Keeps the white caption readable on any cover: the bottom third reads as a caption band. */
@Composable
internal fun CaptionShade(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                SHADE_START to Color.Transparent,
                SHADE_MIDDLE to Color(SHADE_MIDDLE_ARGB),
                1f to Color(SHADE_END_ARGB),
            ),
        ),
    )
}

@Composable
internal fun CardCaption(card: NovelGridCard, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
        card.statusLabel?.let { label ->
            StatusPill(label)
            Spacer(Modifier.height(6.dp))
        }

        CardTitle(card.title)
        card.author?.takeIf { it.isNotBlank() }?.let { name ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = name,
                color = Color.White.copy(alpha = AUTHOR_ALPHA),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusPill(label: String) {
    Text(
        text = label.uppercase(),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = STATUS_PILL_ALPHA))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** The soft shadow keeps the title sharp on a very light cover, where white alone would drown. */
@Composable
private fun CardTitle(title: String) {
    Text(
        text = title,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge.copy(
            shadow = Shadow(
                color = Color(TITLE_SHADOW_ARGB),
                offset = Offset(0f, 1f),
                blurRadius = TITLE_SHADOW_BLUR,
            ),
        ),
        fontWeight = FontWeight.Bold,
        maxLines = TITLE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        lineHeight = MaterialTheme.typography.labelLarge.fontSize * TITLE_LINE_HEIGHT_FACTOR,
    )
}

@Composable
internal fun UnreadBadge(unreadCount: Long, modifier: Modifier = Modifier) {
    if (unreadCount <= 0) return

    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.padding(6.dp),
    ) {
        Text(
            text = unreadCountLabel(unreadCount),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/**
 * The heart's `clickable` sits on a child of the card: Compose hands pointers to children first, so a tap on the heart
 * is consumed here and reaches neither the card's tap nor its long press. Actionable, it grows to 32 dp, the size a
 * finger hits without aiming.
 */
@Composable
internal fun LibraryHeart(inLibrary: Boolean, onToggle: (() -> Unit)?, modifier: Modifier = Modifier) {
    if (!inLibrary && onToggle == null) return

    val actionable = onToggle != null
    val tileSize = if (actionable) ACTIONABLE_HEART_TILE else MARKER_HEART_TILE
    val iconSize = if (actionable) ACTIONABLE_HEART_ICON else MARKER_HEART_ICON
    val icon = if (inLibrary) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    val tint = if (inLibrary) MaterialTheme.colorScheme.primary else Color.White
    val toggleOnClick = onToggle?.let { Modifier.clickable(onClick = it) } ?: Modifier

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(4.dp)
            .size(tileSize)
            .clip(CircleShape)
            .background(Color(HEART_BACKDROP_ARGB))
            .then(toggleOnClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = libraryHeartDescription(inLibrary, actionable),
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
internal fun ReadingProgressBar(readFraction: Float?, modifier: Modifier = Modifier) {
    val fraction = partialReadFraction(readFraction) ?: return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(Color.White.copy(alpha = PROGRESS_TRACK_ALPHA)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}
