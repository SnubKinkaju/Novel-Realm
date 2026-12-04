package com.novelrealm.mobile.feature.explore.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction

private const val VEIL_START = 0.6f
private const val VEIL_END = 1f
private const val VEIL_ARGB = 0x66000000
private const val TITLE_LINES = 2

/** The grid already insets its rows by 16 dp: the 4 dp here bring the first poster to 20 dp. */
@Composable
internal fun NovelRow(
    novels: List<NovelResponse>,
    followedNovelIds: Set<Long>,
    onAction: (ExploreAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(items = novels, key = { it.id }) { novel ->
            NovelRowCard(
                novel = novel,
                inLibrary = novel.id in followedNovelIds,
                onClick = { onAction(ExploreAction.OpenNovel(novel.id)) },
                onToggleLibrary = { onAction(ExploreAction.ToggleLibrary(novel.id)) },
            )
        }
    }
}

@Composable
private fun NovelRowCard(
    novel: NovelResponse,
    inLibrary: Boolean,
    onClick: () -> Unit,
    onToggleLibrary: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .width(124.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box(modifier = Modifier.clip(shape)) {
            NovelCover(
                coverUrl = novel.coverImageUrl,
                contentDescription = novel.title,
                frame = CoverFrame(ratio = COVER_RATIO_BOOK, shape = shape),
                modifier = Modifier.fillMaxWidth(),
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(VEIL_START to Color.Transparent, VEIL_END to Color(VEIL_ARGB))),
            )

            HeartButton(
                inLibrary = inLibrary,
                onToggle = onToggleLibrary,
                size = HeartSize.ROW,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp),
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = novel.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        novel.author.takeIf { it.isNotBlank() }?.let { author ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = author,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}
