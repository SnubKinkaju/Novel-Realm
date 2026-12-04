package com.novelrealm.mobile.feature.explore.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import kotlin.math.abs

internal val HeroShape = RoundedCornerShape(24.dp)

private const val HERO_COVER_RATIO = 3f / 4f
private const val COVER_PARALLAX = 0.20f
private const val CAPTION_SHIFT_PIXELS = 60f
private const val SCRIM_CLEAR_STOP = 0.30f
private const val SCRIM_MIDDLE_STOP = 0.68f
private const val SCRIM_END_STOP = 1f
private const val SCRIM_MIDDLE_ARGB = 0xB3000000
private const val SCRIM_END_ARGB = 0xF2000005
private const val AUTHOR_ALPHA = 0.78f
private const val SEPARATOR_ALPHA = 0.5f
private const val BADGE_ALPHA = 0.18f
private const val TITLE_LINES = 2

internal fun novelStatusLabel(status: NovelStatus): String = when (status) {
    NovelStatus.ONGOING -> "En cours"
    NovelStatus.COMPLETED -> "Terminé"
    NovelStatus.UNKNOWN_DEFAULT_OPEN_API -> "Roman"
}

/**
 * A page of the carousel. [pageOffset] is 0 when the page is centred and ±1 on its neighbours: the caption fades and
 * slides as the page leaves, and the cover moves slower than the swipe, for depth.
 */
@Composable
internal fun HeroCard(
    novel: NovelResponse,
    inLibrary: Boolean,
    pageOffset: Float,
    onAction: (ExploreAction) -> Unit,
) {
    val offset = pageOffset.coerceIn(-1f, 1f)
    val openNovel = { onAction(ExploreAction.OpenNovel(novel.id)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .clickable(onClick = openNovel),
    ) {
        NovelCover(
            coverUrl = novel.coverImageUrl,
            contentDescription = novel.title,
            frame = CoverFrame(ratio = HERO_COVER_RATIO, shape = HeroShape),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offset * size.width * COVER_PARALLAX },
        )

        Box(modifier = Modifier.matchParentSize().background(heroScrim()))
        HeartButton(
            inLibrary = inLibrary,
            onToggle = { onAction(ExploreAction.ToggleLibrary(novel.id)) },
            size = HeartSize.HERO,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
        )

        HeroCaption(
            novel = novel,
            onDiscover = openNovel,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 34.dp, top = 20.dp)
                .graphicsLayer {
                    alpha = 1f - abs(offset)
                    translationX = -offset * CAPTION_SHIFT_PIXELS
                },
        )
    }
}

private fun heroScrim(): Brush = Brush.verticalGradient(
    SCRIM_CLEAR_STOP to Color.Transparent,
    SCRIM_MIDDLE_STOP to Color(SCRIM_MIDDLE_ARGB),
    SCRIM_END_STOP to Color(SCRIM_END_ARGB),
)

@Composable
private fun HeroCaption(novel: NovelResponse, onDiscover: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent),
            )

            Spacer(Modifier.width(7.dp))
            Text(
                text = "À LA UNE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = accent,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = novel.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(7.dp))
        HeroByline(author = novel.author.takeIf { it.isNotBlank() }, status = novelStatusLabel(novel.status))
        Spacer(Modifier.height(16.dp))
        HeroCallToAction(label = "Découvrir", onClick = onDiscover)
    }
}

@Composable
private fun HeroByline(author: String?, status: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (author != null) {
            Text(
                text = author,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = AUTHOR_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        if (status != null) {
            if (author != null) {
                Spacer(Modifier.width(8.dp))
                BylineSeparator()
                Spacer(Modifier.width(8.dp))
            }

            StatusBadge(label = status)
        }
    }
}

@Composable
private fun BylineSeparator() {
    Box(
        modifier = Modifier
            .size(3.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = SEPARATOR_ALPHA)),
    )
}

@Composable
private fun StatusBadge(label: String) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = BADGE_ALPHA))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun HeroCallToAction(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
