package com.novelrealm.mobile.core.ui.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val DARK_SURFACE_LUMINANCE = 0.5f
private const val DARK_SHEET_ARGB = 0xFF1C1C22
private const val HANDLE_ALPHA = 0.2f
private const val CLOSE_BACKGROUND_ALPHA = 0.08f
private const val CLOSE_TINT_ALPHA = 0.7f
private const val SEPARATOR_ALPHA = 0.06f
private const val PILL_CORNER_PERCENT = 50
private const val ACTIVE_TAB_ALPHA = 0.16f
private val EMPTY_RESULTS_HEIGHT = 120.dp
private val ACTIVE_TAB_EMOJI_SIZE = 21.sp
private val TAB_EMOJI_SIZE = 18.sp

@Composable
fun EmojiPickerSheet(
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var categoryIndex by remember { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()
    val results = remember(query) { EmojiCatalog.search(query) }
    val searching = query.isNotBlank()

    PickerSurface(modifier) {
        PickerHeader(onClose)
        Spacer(Modifier.height(14.dp))
        EmojiSearchField(query = query, onQueryChange = { query = it })
        Spacer(Modifier.height(14.dp))

        val category = EmojiCatalog.CATEGORIES[categoryIndex]

        if (searching && results.isEmpty()) {
            NoEmojiFound(query)
        } else {
            EmojiGrid(
                emojis = if (searching) results else category.emojis,
                title = category.label.takeUnless { searching },
                state = gridState,
                onPick = onPick,
            )
        }

        // The results of a search already cross every category.
        if (!searching) {
            CategoryFooter(selected = categoryIndex, onSelect = { categoryIndex = it })
        }
    }
}

/**
 * In a dark theme, the default surface merges with the page: a lighter neutral grey detaches the sheet. Deciding on the
 * luminance holds for the reader themes too.
 */
@Composable
private fun PickerSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val sheetColor = if (surfaceColor.luminance() < DARK_SURFACE_LUMINANCE) Color(DARK_SHEET_ARGB) else surfaceColor

    Surface(
        color = sheetColor,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        tonalElevation = 0.dp,
        shadowElevation = 24.dp,
        modifier = modifier
            .fillMaxWidth()
            // Swallows the taps on the sheet so that they never reach the scrim that closes it.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = HANDLE_ALPHA)),
            )

            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun PickerHeader(onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Réactions",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = CLOSE_BACKGROUND_ALPHA))
                .clickable(onClick = onClose),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Fermer",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = CLOSE_TINT_ALPHA),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun NoEmojiFound(query: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(EMPTY_RESULTS_HEIGHT),
    ) {
        Text(
            text = "Aucun emoji pour « $query »",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The first emoji of each category stands for its tab: there is no room for a label. */
@Composable
private fun CategoryFooter(selected: Int, onSelect: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(top = 10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = SEPARATOR_ALPHA)),
        )

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            EmojiCatalog.CATEGORIES.forEachIndexed { index, category ->
                val active = index == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (active) accent.copy(alpha = ACTIVE_TAB_ALPHA) else Color.Transparent)
                        .clickable { onSelect(index) },
                ) {
                    Text(
                        text = category.emojis.first(),
                        fontSize = if (active) ACTIVE_TAB_EMOJI_SIZE else TAB_EMOJI_SIZE,
                    )
                }
            }
        }
    }
}
