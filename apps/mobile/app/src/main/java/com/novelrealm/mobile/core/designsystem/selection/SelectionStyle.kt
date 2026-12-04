package com.novelrealm.mobile.core.designsystem.selection

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The colors of an element the reader chooses: a genre chip, a shelf, a sort option, a reading status, a reader
 * setting.
 *
 * The accent tints the content, not the background: a selected element shows its text and icon in the accent color, on
 * a veil of that color, ringed with a border. A solid accent fill is kept for real buttons; applied to selections too,
 * a mere genre chip shouted louder than the action button beside it.
 */
@Immutable
data class SelectionStyle(
    val container: Color,
    val content: Color,
    /** [Color.Transparent] when not selected: a border on every element would double them all. */
    val border: Color,
)

/** Dense enough to show in the light theme as in the dark one. */
private const val SELECTED_CONTAINER_ALPHA = 0.16f

private const val SELECTED_BORDER_ALPHA = 0.5f

@Composable
fun selectionStyle(selected: Boolean): SelectionStyle = if (selected) {
    SelectionStyle(
        container = MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_CONTAINER_ALPHA),
        content = MaterialTheme.colorScheme.primary,
        border = MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_BORDER_ALPHA),
    )
} else {
    SelectionStyle(
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        border = Color.Transparent,
    )
}
