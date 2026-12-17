package com.novelrealm.mobile.feature.quote.arrangement

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.novelrealm.mobile.core.data.cardprint.arrangement.CardArrangement
import com.novelrealm.mobile.core.data.cardprint.arrangement.LayerBox
import com.novelrealm.mobile.core.data.cardprint.arrangement.SceneLayer
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.printing.CardPainter
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.StageContext

private val SNAP_REACH = NrSpace.sm
private val GRAB_REACH = NrSpace.lg
private val DASH = NrSpace.xs

/** What the gestures of the stage need: the scene, the haptics, and how near a guide snaps and a finger grabs. */
private class BlockTouches(val scene: CardScene, val haptics: NrHaptics, val snap: Float, val grab: Float)

/** The block a finger moves, where it stands now, and the guides it snapped to. */
internal data class LiveBlock(val layer: SceneLayer, val guideX: Float?, val guideY: Float?)

/**
 * One block under a finger, in card pixels: its centre follows the finger freely, and what is shown is that centre
 * snapped to the guides, then kept inside the safe area. A light tick marks each guide met.
 */
private class BlockDrag(scene: CardScene, private val target: SceneLayer, private val reach: Float,
    private val haptics: NrHaptics) {
    private val card = LayerBox(0f, 0f, scene.width.toFloat(), scene.height.toFloat())
    private val safe = scene.arrangement.safe
    private val guides = CardArrangement.guides(card, safe,
        scene.layers.filter { it.layer != target.layer }.map { it.placed }, scene.arrangement.story)
    private var centre = Offset(target.placed.centerX, target.placed.centerY)
    private var scale = target.scale
    private var shown = LiveBlock(target, null, null)

    val layer: CardLayer get() = target.layer

    fun moved(dx: Float, dy: Float, zoom: Float): LiveBlock {
        centre += Offset(dx, dy)
        scale = CardArrangement.scale(scale * zoom, target.home, safe)

        val snapped = CardArrangement.snap(target.home.centred(centre.x, centre.y, scale), guides, reach)
        val met = (snapped.x != null && snapped.x != shown.guideX) || (snapped.y != null && snapped.y != shown.guideY)

        if (met) haptics.tick()

        shown = LiveBlock(target.copy(placed = CardArrangement.clamp(snapped.box, safe)), snapped.x, snapped.y)

        return shown
    }

    fun placement(): LayerPlacement = CardArrangement.placement(shown.layer.placed, scale, safe)
}

/**
 * The block under a point of the card: the smallest of those the point is on, else the smallest within reach of the
 * finger.
 */
private fun layerAt(scene: CardScene, x: Float, y: Float, reach: Float): SceneLayer? {
    val area = { layer: SceneLayer -> layer.placed.width * layer.placed.height }

    return scene.layers.filter { it.placed.contains(x, y) }.minByOrNull(area)
        ?: scene.layers.filter { it.placed.grown(reach).contains(x, y) }.minByOrNull(area)
}

/**
 * The card while the layout tool is open: a finger drags a block of text, two fingers scale it, a double tap puts it
 * back where the template sets it. Every block wears a dashed outline; the guides show while a block snaps to them.
 * The move is drawn live and kept once, when the fingers lift.
 */
@Composable
internal fun ArrangeStage(context: StageContext, modifier: Modifier = Modifier) {
    val scene = context.state.scenes.current?.scene ?: return
    val latest = rememberUpdatedState(context)
    val haptics = rememberNrHaptics()
    val density = LocalDensity.current
    val touches = remember(scene, haptics, density) {
        with(density) { BlockTouches(scene, haptics, SNAP_REACH.toPx(), GRAB_REACH.toPx()) }
    }

    val live = remember(scene) { mutableStateOf<LiveBlock?>(null) }

    Box(modifier.fillMaxSize()
        .pointerInput(touches) {
            blockGestures(touches, { live.value = it }) { layer, placement ->
                latest.value.onAction(ForgeAction.Edit(CardEdit.Place(layer, placement)))
            }
        }
        .pointerInput(touches) {
            val ratio = scene.width.toFloat() / size.width

            detectTapGestures(onDoubleTap = { point ->
                val layer = layerAt(scene, point.x * ratio, point.y * ratio, touches.grab * ratio)

                if (layer?.moved == true) latest.value.onAction(ForgeAction.Edit(CardEdit.Place(layer.layer, null)))
            })
        }) {
        MovingScene(scene) { live.value?.layer }
        BlockOutlines(scene, { live.value }, context.appearance.colors.accentInk)
    }
}

/** The scene, the block a finger moves drawn where it stands: [moving] is read at each draw, so a drag only redraws. */
@Composable
private fun MovingScene(scene: CardScene, moving: () -> SceneLayer?) {
    val painter = remember { CardPainter() }

    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / scene.width, pivot = Offset.Zero) {
            drawIntoCanvas { painter.draw(it.nativeCanvas, scene, null, moving()) }
        }
    }
}

/** A finger that lands on a block moves it once past the touch slop; any other touch is left to the taps. */
private suspend fun PointerInputScope.blockGestures(touches: BlockTouches, onMove: (LiveBlock) -> Unit,
    onEnd: (CardLayer, LayerPlacement) -> Unit) {
    val scene = touches.scene
    val ratio = scene.width.toFloat() / size.width

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val target = layerAt(scene, down.position.x * ratio, down.position.y * ratio, touches.grab * ratio)
            ?: return@awaitEachGesture
        val drag = BlockDrag(scene, target, touches.snap * ratio, touches.haptics)
        var travel = 0f
        var moving = false

        do {
            val event = awaitPointerEvent()
            val pan = event.calculatePan()
            val zoom = event.calculateZoom()
            travel += pan.getDistance()
            moving = moving || travel > viewConfiguration.touchSlop || zoom != 1f

            if (moving) {
                onMove(drag.moved(pan.x * ratio, pan.y * ratio, zoom))
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })

        if (moving) onEnd(drag.layer, drag.placement())
    }
}

/**
 * A dashed outline around each block, solid around the one moving, and the guides it snapped to across the card.
 * While a block moves on a story, the rows the story's own bars cover are shaded.
 */
@Composable
private fun BlockOutlines(scene: CardScene, moving: () -> LiveBlock?, accent: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val live = moving()
        val ratio = size.width / scene.width
        val stroke = NrLayout.hairline.toPx()
        val dashed = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx())))
        val story = scene.arrangement.story

        if (live != null && story != null) {
            drawRect(NrPigment.black.copy(alpha = Opacity.scrim), Offset.Zero, Size(size.width, story.top * ratio))
            drawRect(NrPigment.black.copy(alpha = Opacity.scrim), Offset(0f, story.bottom * ratio),
                Size(size.width, size.height - story.bottom * ratio))
        }

        scene.layers.forEach { layer ->
            val moved = live?.layer?.takeIf { it.layer == layer.layer }
            val dragged = moved != null
            val box = moved?.placed ?: layer.placed

            val tint = accent.copy(alpha = if (dragged) 1f else Opacity.overlay)

            drawRect(tint, Offset(box.left * ratio, box.top * ratio), Size(box.width * ratio, box.height * ratio),
                style = if (dragged) Stroke(stroke) else dashed)
        }

        live?.guideX?.let { drawLine(accent, Offset(it * ratio, 0f), Offset(it * ratio, size.height), stroke) }
        live?.guideY?.let { drawLine(accent, Offset(0f, it * ratio), Offset(size.width, it * ratio), stroke) }
    }
}
