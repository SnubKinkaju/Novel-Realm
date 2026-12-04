package com.novelrealm.mobile.core.ui.emoji

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val GRID_COLUMNS = 7
private val GRID_HEIGHT = 300.dp
private const val TITLE_ALPHA = 0.45f
private val EMOJI_SIZE = 25.sp

/** The emojis of a category under its [title], or the flat results of a search when [title] is null. */
@Composable
internal fun EmojiGrid(
    emojis: List<String>,
    title: String?,
    state: LazyGridState,
    onPick: (String) -> Unit,
) {
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Fixed(GRID_COLUMNS),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().height(GRID_HEIGHT),
    ) {
        if (title != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = TITLE_ALPHA),
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }

        items(emojis, key = { it }) { emoji ->
            EmojiCell(emoji = emoji, onClick = { onPick(emoji) })
        }
    }
}

@Composable
private fun EmojiCell(emoji: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Text(text = emoji, fontSize = EMOJI_SIZE)
    }
}
