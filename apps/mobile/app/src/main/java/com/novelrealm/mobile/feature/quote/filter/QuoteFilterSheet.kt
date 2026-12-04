package com.novelrealm.mobile.feature.quote.filter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.NovelQuoteCountResponse
import com.novelrealm.mobile.core.designsystem.sheet.SheetScrim
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesUiState

private const val HANDLE_ALPHA = 0.35f
private const val GROUP_TITLE_ALPHA = 0.7f

// Capped then scrolling: with twenty novels in the collection, an unbounded panel would cover the whole screen and hide
// the list it is filtering.
private val MAX_OPTIONS_HEIGHT = 420.dp

/** Each choice applies at once, with no button to confirm. */
@Composable
internal fun QuoteFilterSheet(
    visible: Boolean,
    uiState: MyQuotesUiState,
    onFiltersChange: (QuoteFilters) -> Unit,
    onClose: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            SheetScrim(onDismiss = onClose, modifier = Modifier.fillMaxSize())
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FilterPanel(uiState = uiState, onFiltersChange = onFiltersChange, onClose = onClose)
        }
    }
}

@Composable
private fun FilterPanel(uiState: MyQuotesUiState, onFiltersChange: (QuoteFilters) -> Unit, onClose: () -> Unit) {
    val filters = uiState.filters

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 4.dp,
        shadowElevation = 16.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            SheetHandle()

            Spacer(Modifier.height(14.dp))
            SheetHeader(
                canReset = filters.activeCount > 0,
                onReset = { onFiltersChange(QuoteFilters()) },
                onClose = onClose,
            )

            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = MAX_OPTIONS_HEIGHT)
                    .verticalScroll(rememberScrollState()),
            ) {
                NovelGroup(
                    counts = uiState.counts,
                    selectedNovelId = filters.novelId,
                    onSelect = { novelId -> onFiltersChange(filters.copy(novelId = novelId)) },
                )

                FilterGroup(title = "Trier par") {
                    QuoteSort.entries.forEach { option ->
                        FilterOption(
                            label = option.label,
                            selected = filters.sort == option,
                            onClick = { onFiltersChange(filters.copy(sort = option)) },
                        )
                    }
                }

                FilterGroup(title = "Période") {
                    QuotePeriod.entries.forEach { option ->
                        FilterOption(
                            label = option.label,
                            selected = filters.period == option,
                            onClick = { onFiltersChange(filters.copy(period = option)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHandle() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
        )
    }
}

@Composable
private fun SheetHeader(canReset: Boolean, onReset: () -> Unit, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 20.dp, end = 12.dp),
    ) {
        Text(
            text = "Filtrer",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )

        if (canReset) {
            Text(
                text = "Réinitialiser",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Fermer les filtres",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(8.dp)
                .size(20.dp),
        )
    }
}

@Composable
private fun NovelGroup(counts: List<NovelQuoteCountResponse>, selectedNovelId: Long?, onSelect: (Long?) -> Unit) {
    FilterGroup(title = "Roman") {
        FilterOption(
            label = "Tous les romans",
            count = counts.sumOf { it.count },
            selected = selectedNovelId == null,
            onClick = { onSelect(null) },
        )

        counts.forEach { entry ->
            FilterOption(
                label = entry.novelTitle,
                count = entry.count,
                selected = selectedNovelId == entry.novelId,
                onClick = { onSelect(entry.novelId) },
            )
        }
    }
}

@Composable
private fun FilterGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(top = 10.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = GROUP_TITLE_ALPHA),
            modifier = Modifier.padding(start = 20.dp, bottom = 4.dp),
        )

        content()
    }
}

/** Rows rather than chips: a novel title can be long. The check box keeps its place when empty to align the labels. */
@Composable
private fun FilterOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Long? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (count != null) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.width(10.dp))
        }

        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
