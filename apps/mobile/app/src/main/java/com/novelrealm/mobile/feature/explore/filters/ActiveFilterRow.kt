package com.novelrealm.mobile.feature.explore.filters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val TAG_ALPHA = 0.14f

/** The sort and the status chosen in the sheet, each removed with a tap; the genre row above shows the genre. */
@Composable
internal fun ActiveFilterRow(
    filter: ExploreFilter,
    onSortSelect: (ExploreSort) -> Unit,
    onStatusSelect: (ExploreStatus) -> Unit,
) {
    val sortActive = filter.sort != ExploreSort.DEFAULT
    val statusActive = filter.status != ExploreStatus.ALL

    if (!sortActive && !statusActive) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
    ) {
        if (sortActive) {
            RemovableTag(label = filter.sort.label, onRemove = { onSortSelect(ExploreSort.DEFAULT) })
        }

        if (statusActive) {
            RemovableTag(label = filter.status.label, onRemove = { onStatusSelect(ExploreStatus.ALL) })
        }
    }
}

@Composable
private fun RemovableTag(label: String, onRemove: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = TAG_ALPHA),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClick = onRemove)
                .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Filled.Close,
                contentDescription = "Retirer le filtre $label",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
