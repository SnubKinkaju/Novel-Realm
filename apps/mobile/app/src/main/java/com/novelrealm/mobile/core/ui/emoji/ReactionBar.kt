package com.novelrealm.mobile.core.ui.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val BAR_BACKGROUND_ALPHA = 0.9f
private const val MORE_BACKGROUND_ALPHA = 0.07f
private val TILE_SIZE = 28.dp
private val EMOJI_SIZE = 16.sp
private val MORE_ICON_SIZE = 15.dp

/**
 * The quick reaction bar, the same under a paragraph and under a comment: the quick emojis of [EmojiCatalog.QUICK] and
 * a "+" towards the full picker. It lives in the flow of the text, so the caller inserts it where it wants it and
 * removes it through its state: it does not close itself on a tap beside it.
 */
@Composable
fun ReactionBarInline(
    onPick: (String) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = BAR_BACKGROUND_ALPHA))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        EmojiCatalog.QUICK.forEach { emoji ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(TILE_SIZE)
                    .clip(CircleShape)
                    .clickable { onPick(emoji) },
            ) {
                Text(text = emoji, fontSize = EMOJI_SIZE)
            }
        }

        MoreEmojisButton(onMore)
    }
}

@Composable
private fun MoreEmojisButton(onMore: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(TILE_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = MORE_BACKGROUND_ALPHA))
            .clickable(onClick = onMore),
    ) {
        Icon(
            imageVector = Icons.Outlined.AddReaction,
            contentDescription = "Plus d'emojis",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(MORE_ICON_SIZE),
        )
    }
}
