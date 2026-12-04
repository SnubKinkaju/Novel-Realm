package com.novelrealm.mobile.feature.explore.editorial

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import kotlinx.coroutines.delay

private const val AUTO_ADVANCE_MILLIS = 5000L
private const val IDLE_DOT_ALPHA = 0.45f

/**
 * The featured novels, one page each. The carousel advances by itself and pauses while a finger drags it, so that it
 * never fights the finger; a single novel is a still hero, without dots nor advance.
 */
@Composable
internal fun NovelHeroCarousel(
    novels: List<NovelResponse>,
    followedNovelIds: Set<Long>,
    onAction: (ExploreAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { novels.size })
    val several = novels.size > 1

    if (several) AutoAdvance(pagerState, pageCount = novels.size)

    Box(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeroShape),
        ) { page ->
            val novel = novels[page]
            HeroCard(
                novel = novel,
                inLibrary = novel.id in followedNovelIds,
                pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
                onAction = onAction,
            )
        }

        if (several) {
            HeroDots(
                count = novels.size,
                current = pagerState.currentPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            )
        }
    }
}

@Composable
private fun AutoAdvance(pagerState: PagerState, pageCount: Int) {
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pagerState, dragged) {
        if (dragged) return@LaunchedEffect

        while (true) {
            delay(AUTO_ADVANCE_MILLIS)

            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % pageCount)
            }
        }
    }
}

@Composable
private fun HeroDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(
                targetValue = if (active) 20.dp else 6.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "dotWidth",
            )

            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(if (active) accent else Color.White.copy(alpha = IDLE_DOT_ALPHA)),
            )
        }
    }
}
