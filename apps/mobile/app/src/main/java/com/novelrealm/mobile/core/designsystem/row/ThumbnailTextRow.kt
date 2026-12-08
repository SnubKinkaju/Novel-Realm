package com.novelrealm.mobile.core.designsystem.row

// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha

internal val ThumbnailArtworkSize = 44.dp

@Composable
internal fun ThumbnailTextRow(text: ThumbnailText, modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null, thumbnail: @Composable () -> Unit) {
    val (title, detail, read) = text
    val colors = MaterialTheme.colorScheme
    val ink = colors.onSurface.copy(alpha = if (read == true) ContentAlpha.DISABLED else 1f)

    val vertical = if (trailing == null) 6.dp else 4.dp
    val end = if (trailing == null) 16.dp else 4.dp
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp)
        .padding(start = 16.dp, end = end, top = vertical, bottom = vertical),
        verticalAlignment = Alignment.CenterVertically) {
        thumbnail()
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (read == false) {
                    Box(Modifier.size(8.dp).background(colors.primary, CircleShape))
                    Spacer(Modifier.width(4.dp))
                }

                Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                    color = ink)
            }
        }

        trailing?.invoke()
    }
}

internal data class ThumbnailText(val title: String, val detail: String, val read: Boolean? = null)
