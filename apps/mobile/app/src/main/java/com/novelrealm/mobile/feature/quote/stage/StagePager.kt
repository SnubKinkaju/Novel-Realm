package com.novelrealm.mobile.feature.quote.stage

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.ForgeEvent
import kotlinx.coroutines.delay

private const val HINT_DELAY = 600L

/**
 * The templates and the saved looks side by side inside the still frame of the card: a swipe changes the look, a tap
 * opens the tool of the part touched, and a vertical swipe turns the pages of a long text.
 */
@Composable
internal fun StagePager(context: StageContext, modifier: Modifier = Modifier) {
    val state = context.state
    val looks = state.pagerLooks
    val index = state.pagerIndex
    val pager = rememberPagerState(index) { looks.size }

    PagerSync(pager, context)

    HorizontalPager(pager, modifier.fillMaxSize().stageTouches(context), beyondViewportPageCount = 1) { page ->
        val scene = if (page == index) state.scenes.current?.scene else looks.getOrNull(page)?.let(state.scenes::of)
        val thumb = state.strip.getOrNull(page)?.bitmap

        Crossfade(scene, label = "page", animationSpec = context.appearance.motion.effect(Duration.fast)) { shown ->
            PagerPage(shown, thumb)
        }
    }
}

@Composable
private fun PagerPage(scene: CardScene?, thumb: Bitmap?) {
    when {
        scene != null -> SceneCanvas(scene)
        thumb != null -> Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else -> Box(Modifier.fillMaxSize())
    }
}

/** Keeps the pager and the card's look together, both ways, and plays the first-run hint. */
@Composable
private fun PagerSync(pager: PagerState, context: StageContext) {
    val haptics = rememberNrHaptics()
    val latest = rememberUpdatedState(context)
    val nudge = with(LocalDensity.current) { NrSpace.xxl.toPx() }
    val index = context.state.pagerIndex

    LaunchedEffect(index) {
        if (pager.settledPage != index && !pager.isScrollInProgress) {
            pager.animateScrollToPage(index, animationSpec = context.appearance.motion.controlSpring())
        }
    }

    SideEffect(pager.settledPage) {
        val current = latest.value.state
        val look = current.pagerLooks.getOrNull(pager.settledPage) ?: return@SideEffect

        if (pager.settledPage == current.pagerIndex) return@SideEffect

        haptics.segmentTick()
        latest.value.onAction(ForgeAction.Edit(CardEdit.Look(look)))
    }

    LaunchedEffect(context.state.hint) {
        if (!context.state.hint) return@LaunchedEffect

        if (context.appearance.motion != NrMotion.Instant) {
            delay(HINT_DELAY)
            pager.animateScrollBy(nudge, context.appearance.motion.controlSpring())
            pager.animateScrollBy(-nudge, context.appearance.motion.controlSpring())
        }

        latest.value.onAction(ForgeAction.Consumed(ForgeEvent.HINT))
    }
}
