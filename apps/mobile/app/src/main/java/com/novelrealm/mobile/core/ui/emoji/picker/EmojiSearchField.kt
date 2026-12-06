package com.novelrealm.mobile.core.ui.emoji.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private val FieldHeight = 44.dp

/**
 * The search field does not take the keyboard on opening: the picker opens to react with a tap, and a keyboard popping
 * up would cover half of the emoji. Touching it takes the focus and expands the sheet.
 */
@Composable
internal fun EmojiSearchField(query: String, onQueryChange: (String) -> Unit, onFocus: () -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(FieldHeight)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.surfaceContainerHighest)
            .padding(start = NrSpace.md),
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariant,
            modifier = Modifier.size(NrSize.iconInline))
        Spacer(Modifier.width(NrSpace.sm))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Rechercher un emoji", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
            )
        }

        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Effacer", tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(NrSize.iconInline))
            }
        } else {
            Spacer(Modifier.width(NrSpace.md))
        }
    }
}
