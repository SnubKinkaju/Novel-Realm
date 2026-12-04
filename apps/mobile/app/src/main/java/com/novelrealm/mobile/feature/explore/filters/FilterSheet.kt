package com.novelrealm.mobile.feature.explore.filters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.designsystem.selection.selectionStyle
import com.novelrealm.mobile.core.designsystem.settings.SegmentedChoice
import com.novelrealm.mobile.core.designsystem.settings.SegmentedChoices
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction

/** Four segments side by side would cut their labels on a narrow screen: the sorts go two by two. */
private const val SORTS_PER_ROW = 2
private const val HANDLE_ALPHA = 0.35f
private const val ROUND_HANDLE_PERCENT = 50

@Composable
internal fun FilterSheet(
    filter: ExploreFilter,
    onAction: (ExploreAction) -> Unit,
    onReset: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            SheetHandle()
            SheetTitle(resetEnabled = filter.isActive, onReset = onReset)
            SheetLabel("Trier par")
            SortOptions(selected = filter.sort, onSortSelect = { onAction(ExploreAction.SelectSort(it)) })
            SheetLabel("Statut")
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                SegmentedChoice(
                    choices = SegmentedChoices(
                        options = ExploreStatus.entries.toList(),
                        selected = filter.status,
                        label = { it.label },
                    ),
                    onSelect = { onAction(ExploreAction.SelectStatus(it)) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.SheetHandle() {
    Box(
        modifier = Modifier
            .padding(top = 10.dp)
            .align(Alignment.CenterHorizontally)
            .size(width = 38.dp, height = 4.dp)
            .clip(RoundedCornerShape(ROUND_HANDLE_PERCENT))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
    )
}

@Composable
private fun SheetTitle(resetEnabled: Boolean, onReset: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 14.dp),
    ) {
        Text(
            text = "Trier et filtrer",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )

        TextButton(onClick = onReset, enabled = resetEnabled) {
            Text("Réinitialiser", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SortOptions(selected: ExploreSort, onSortSelect: (ExploreSort) -> Unit) {
    Column {
        ExploreSort.entries.chunked(SORTS_PER_ROW).forEach { sorts ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            ) {
                sorts.forEach { sort ->
                    SortOption(
                        label = sort.label,
                        selected = selected == sort,
                        onClick = { onSortSelect(sort) },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (sorts.size < SORTS_PER_ROW) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SortOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(13.dp)
    val style = selectionStyle(selected)
    Surface(
        color = style.container,
        shape = shape,
        modifier = modifier.border(1.dp, style.border, shape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = style.content,
                    modifier = Modifier.size(16.dp),
                )

                Spacer(Modifier.width(6.dp))
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = style.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}
