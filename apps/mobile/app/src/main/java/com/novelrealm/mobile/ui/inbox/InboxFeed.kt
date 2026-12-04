package com.novelrealm.mobile.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.ui.date.relativeDayLabel
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen

private const val RETRY_LABEL = "Réessayer"
private const val DAY_HEADER_ALPHA = 0.65f
private const val EMPTY_ICON_ALPHA = 0.28f
private const val EMPTY_TITLE_ALPHA = 0.8f
private const val SELECTED_PILL_ALPHA = 0.14f
private const val PILL_ALPHA = 0.5f

private val ToolbarHeight = 36.dp
private val EmptyIconSize = 52.dp
private val LoadMoreSpinnerSize = 20.dp

/** A page of a tab, whatever it lists: the two view models expose the same paging. */
internal data class FeedPage<T>(
    val items: List<T>,
    val isLoading: Boolean,
    val error: String?,
    val isLoadingMore: Boolean,
    val endReached: Boolean,
)

internal data class EmptyFeedText(val icon: ImageVector, val title: String, val subtitle: String)

/** How a tab lists its items: [key] must be unique, [dateOf] groups them by day. */
internal data class FeedSpec<T>(
    val key: (T) -> Any,
    val dateOf: (T) -> String?,
    val empty: EmptyFeedText,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
)

@Composable
internal fun <T> InboxFeed(
    page: FeedPage<T>,
    spec: FeedSpec<T>,
    listState: LazyListState,
    itemContent: @Composable (T) -> Unit,
) {
    when {
        page.isLoading -> LoadingScreen()
        page.error != null -> EmptyScreen(message = page.error, actionLabel = RETRY_LABEL, onAction = spec.onRetry)
        page.items.isEmpty() -> InboxEmpty(text = spec.empty)
        else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 28.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            dayGroupedItems(items = page.items, spec = spec, itemContent = itemContent)

            if (!page.endReached) loadMoreItem(isLoading = page.isLoadingMore, onClick = spec.onLoadMore)
        }
    }
}

/**
 * Sections the list by day, "Aujourd'hui", "Hier" or a date, so that fifty cards do not form a wall without landmarks.
 * The server sends the most recent first, and the order received is kept rather than sorted again.
 */
private fun <T> LazyListScope.dayGroupedItems(
    items: List<T>,
    spec: FeedSpec<T>,
    itemContent: @Composable (T) -> Unit,
) {
    var currentDay: String? = null
    items.forEach { entry ->
        val day = relativeDayLabel(spec.dateOf(entry))

        if (day != currentDay) {
            currentDay = day
            item(key = "day-$day", contentType = "day") { DayHeader(day) }
        }

        item(key = spec.key(entry), contentType = "card") {
            itemContent(entry)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DayHeader(label: String) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DAY_HEADER_ALPHA),
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

private fun LazyListScope.loadMoreItem(isLoading: Boolean, onClick: () -> Unit) {
    item(contentType = "more") {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(LoadMoreSpinnerSize), strokeWidth = 2.dp)
            } else {
                Text(
                    text = "Voir plus",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClick)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun InboxEmpty(text: EmptyFeedText) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 90.dp, start = 32.dp, end = 32.dp),
    ) {
        Icon(
            imageVector = text.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = EMPTY_ICON_ALPHA),
            modifier = Modifier.size(EmptyIconSize),
        )

        Spacer(Modifier.height(14.dp))
        Text(
            text = text.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = EMPTY_TITLE_ALPHA),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(4.dp))
        Text(
            text = text.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun InboxToolbar(
    start: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    end: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding)
            .height(ToolbarHeight),
    ) {
        start()
        Spacer(Modifier.weight(1f))
        end()
    }
}

@Composable
internal fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(PILL_PERCENT))
            .background(
                if (selected) {
                    accent.copy(alpha = SELECTED_PILL_ALPHA)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = PILL_ALPHA)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
    )
}

@Composable
internal fun ToolbarAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}
