package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val CANCEL_LABEL = "Annuler"
private const val QUOTE_LABEL = "Citer"
private const val DISABLED_CONTAINER_ALPHA = 0.12f
private const val DISABLED_CONTENT_ALPHA = 0.38f

/** How a button of the sheet looks: a filled button is the main action, and shows a spinner while it is loading. */
private data class SheetButtonLook(
    val label: String,
    val filled: Boolean,
    val enabled: Boolean,
    val loading: Boolean = false,
)

/** Cancel, then quote: both stay put while the quote is saved, the quote button showing the progress. */
@Composable
internal fun QuoteButtonRow(canConfirm: Boolean, saving: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetButton(
            look = SheetButtonLook(label = CANCEL_LABEL, filled = false, enabled = !saving),
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
        )

        SheetButton(
            look = SheetButtonLook(label = QUOTE_LABEL, filled = true, enabled = canConfirm, loading = saving),
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun SheetTextButton(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun SheetButton(look: SheetButtonLook, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val content = contentColor(look)

    Surface(color = containerColor(look), shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clickable(enabled = look.enabled, onClick = onClick)
                .padding(vertical = 13.dp),
        ) {
            if (look.loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = content)
            } else {
                Text(
                    text = look.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                )
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun containerColor(look: SheetButtonLook): Color = when {
    !look.filled -> MaterialTheme.colorScheme.surfaceVariant
    look.enabled || look.loading -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA)
}

@Composable
@ReadOnlyComposable
private fun contentColor(look: SheetButtonLook): Color = when {
    !look.filled -> MaterialTheme.colorScheme.onSurfaceVariant
    look.enabled || look.loading -> MaterialTheme.colorScheme.onPrimary
    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
}
