package com.novelrealm.mobile.core.ui.catalogcover

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class CoverRowContent(val title: String, val artwork: @Composable (Modifier) -> Unit,
    val titleAlpha: Float = 1f)

@Composable
internal fun CoverListRow(content: CoverRowContent, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        content.artwork(Modifier.size(40.dp))
        Text(content.title, Modifier.weight(1f).padding(horizontal = 16.dp).alpha(content.titleAlpha),
            style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}
