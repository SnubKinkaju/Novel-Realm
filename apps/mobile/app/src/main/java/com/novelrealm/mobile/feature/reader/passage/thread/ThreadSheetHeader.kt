package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction

private const val QUOTE_DESCRIPTION = "Citer"
private const val CLOSE_DESCRIPTION = "Fermer"
private const val HANDLE_ALPHA = 0.3f
private const val PILL_CORNER_PERCENT = 50

/** The header of the sheet: the drag handle, the centred title, then quoting, a rare gesture, and closing. */
@Composable
internal fun ThreadSheetHeader(
    title: String,
    onAction: (PassageSocialAction) -> Unit,
    sheet: SheetDismissState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .sheetHandleDrag(sheet, onDismiss = { onAction(PassageSocialAction.CloseThread) }),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
        )

        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 12.dp),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(top = 10.dp, end = 6.dp),
        ) {
            HeaderIcon(
                icon = Icons.Filled.FormatQuote,
                description = QUOTE_DESCRIPTION,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onAction(PassageSocialAction.QuoteThreadBlock) },
            )

            HeaderIcon(
                icon = Icons.Filled.Close,
                description = CLOSE_DESCRIPTION,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = { onAction(PassageSocialAction.CloseThread) },
            )
        }
    }
}

@Composable
private fun HeaderIcon(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(7.dp)
            .size(19.dp),
    )
}
