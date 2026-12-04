package com.novelrealm.mobile.feature.novel.library

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.selection.selectionStyle
import com.novelrealm.mobile.core.ui.novel.ReadingStatus

private const val SECTION_TITLE = "STATUT DE LECTURE"

private val ChipShape = RoundedCornerShape(12.dp)

@Composable
internal fun ReadingStatusRow(current: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(top = 4.dp, bottom = 20.dp)) {
        Text(
            text = SECTION_TITLE,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = ReadingStatus.entries.toList(), key = { it.id }) { status ->
                StatusChip(status = status, selected = status.id == current, onSelect = onSelect)
            }
        }
    }
}

@Composable
private fun StatusChip(status: ReadingStatus, selected: Boolean, onSelect: (String) -> Unit) {
    val style = selectionStyle(selected)

    Surface(
        color = style.container,
        shape = ChipShape,
        modifier = Modifier.border(1.dp, style.border, ChipShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { onSelect(status.id) }
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Icon(status.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = style.content)
            Spacer(Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = style.content,
            )
        }
    }
}
