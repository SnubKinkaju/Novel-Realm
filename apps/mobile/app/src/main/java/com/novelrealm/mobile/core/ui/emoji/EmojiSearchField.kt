package com.novelrealm.mobile.core.ui.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp

private const val FIELD_BACKGROUND_ALPHA = 0.06f
private const val SEARCH_ICON_ALPHA = 0.45f
private const val PLACEHOLDER_ALPHA = 0.4f
private const val CLEAR_BACKGROUND_ALPHA = 0.12f
private const val CLEAR_TINT_ALPHA = 0.7f

/**
 * The search field does not take the keyboard on opening: the picker opens to react with a tap, and a keyboard popping
 * up covered half of the emojis. The field takes the focus when touched.
 */
@Composable
internal fun EmojiSearchField(query: String, onQueryChange: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = FIELD_BACKGROUND_ALPHA))
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = SEARCH_ICON_ALPHA),
            modifier = Modifier.size(18.dp),
        )

        Spacer(Modifier.width(9.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Rechercher…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = PLACEHOLDER_ALPHA),
                )
            }

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (query.isNotEmpty()) {
            ClearQueryButton(onClear = { onQueryChange("") })
        }
    }
}

@Composable
private fun ClearQueryButton(onClear: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = CLEAR_BACKGROUND_ALPHA))
            .clickable(onClick = onClear),
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Effacer",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = CLEAR_TINT_ALPHA),
            modifier = Modifier.size(12.dp),
        )
    }
}
