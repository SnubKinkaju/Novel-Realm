package com.novelrealm.mobile.feature.quote.stage

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.novelrealm.mobile.core.data.cardprint.printing.CardPainter
import com.novelrealm.mobile.core.data.cardprint.printing.CardRegion
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrReadingGeometry
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.ForgeTool
import kotlin.math.abs

private val PAGE_DISTANCE = NrReadingGeometry.pageDistance
private const val PAGE_VELOCITY = 800f

/**
 * The tool a tap on a part of the card opens: the body opens the text, the credits the signature, else the
 * background.
 */
internal fun toolAt(scene: CardScene, point: Offset, size: IntSize): ForgeTool {
    val ratio = scene.width.toFloat() / size.width

    return when (CardPainter().regionAt(scene, point.x * ratio, point.y * ratio)) {
        CardRegion.BODY -> ForgeTool.TEXTE
        CardRegion.SIGNATURE -> ForgeTool.SIGNATURE
        CardRegion.BACKDROP -> ForgeTool.FOND
    }
}

/**
 * The card while the text tool is open on its letters: a tap on the words writes them anew on the card, as a story
 * editor does, a tap on the credits opens the signature, and a tap on the background closes the tool.
 */
@Composable
internal fun LetterStage(context: StageContext, modifier: Modifier = Modifier) {
    val latest = rememberUpdatedState(context)

    FadingScene(context, modifier.pointerInput(Unit) {
        detectTapGestures { point ->
            val scene = latest.value.state.scenes.current?.scene ?: return@detectTapGestures
            val action = when (toolAt(scene, point, size)) {
                ForgeTool.TEXTE -> ForgeAction.Rewrite(true)
                ForgeTool.SIGNATURE -> ForgeAction.Tool(ForgeTool.SIGNATURE)
                else -> ForgeAction.Tool(null)
            }

            latest.value.onAction(action)
        }
    })
}

/** In the default mode: a tap opens the tool of the part touched, a vertical swipe turns the pages. */
@Composable
internal fun Modifier.stageTouches(context: StageContext): Modifier {
    val latest = rememberUpdatedState(context)
    val haptics = rememberNrHaptics()
    val travel = remember { mutableFloatStateOf(0f) }
    val distance = with(LocalDensity.current) { PAGE_DISTANCE.toPx() }
    val pages = context.state.pages
    val drag = rememberDraggableState { travel.floatValue += it }

    val taps = pointerInput(Unit) {
        detectTapGestures { point ->
            val state = latest.value.state
            val scene = state.scenes.current?.scene ?: return@detectTapGestures
            val tool = toolAt(scene, point, size)

            if (tool != state.tool) latest.value.onAction(ForgeAction.Tool(tool))
        }
    }

    if (pages <= 1) return then(taps)

    return then(taps).draggable(drag, Orientation.Vertical, onDragStarted = { travel.floatValue = 0f },
        onDragStopped = { velocity ->
            val delta = pageDelta(travel.floatValue, velocity, distance)
            val page = latest.value.state.page + delta

            when {
                delta == 0 -> Unit
                page in 0 until pages -> {
                    haptics.segmentTick()
                    latest.value.onAction(ForgeAction.Page(delta))
                }
                else -> haptics.reject()
            }
        })
}

/** The pages a released swipe of [moved] pixels turns: one past [distance] or flung, the way it went, else none. */
private fun pageDelta(moved: Float, velocity: Float, distance: Float): Int = when {
    abs(moved) > distance -> if (moved < 0) 1 else -1
    abs(velocity) > PAGE_VELOCITY -> if (velocity < 0) 1 else -1
    else -> 0
}
