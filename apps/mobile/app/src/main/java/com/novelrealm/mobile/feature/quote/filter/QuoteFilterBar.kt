package com.novelrealm.mobile.feature.quote.filter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesUiState

private const val ACTIVE_BUTTON_ALPHA = 0.16f
private const val IDLE_BUTTON_ALPHA = 0.6f

@Composable
internal fun QuoteFilterBar(uiState: MyQuotesUiState, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
    ) {
        QuoteTotal(total = uiState.total, summary = uiState.filterSummary, modifier = Modifier.weight(1f))

        Spacer(Modifier.width(12.dp))
        FilterButton(activeCount = uiState.filters.activeCount, onClick = onOpen)
    }
}

private fun quoteCountLabel(total: Long): String = if (total <= 1) "$total citation" else "$total citations"

@Composable
private fun QuoteTotal(total: Long, summary: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = quoteCountLabel(total),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (summary != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    val active = activeCount > 0
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val background = if (active) {
        MaterialTheme.colorScheme.primary.copy(alpha = ACTIVE_BUTTON_ALPHA)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = IDLE_BUTTON_ALPHA)
    }

    Surface(color = background, shape = CircleShape) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )

            Spacer(Modifier.width(6.dp))
            Text(
                text = if (active) "Filtres · $activeCount" else "Filtrer",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = tint,
            )
        }
    }
}
