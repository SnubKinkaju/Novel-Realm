package com.novelrealm.mobile.feature.quote.stage

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import com.novelrealm.mobile.core.data.cardprint.artwork.CardFraming
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.ForgeTool

/** A framing gesture under way: the framing the fingers make, drawn without building anything. */
private class FramingDrag(val scene: CardScene, var framing: CardFraming)

/**
 * The card while the background tool is open: one finger moves the picture, two zoom it, a double tap gives the
 * template's framing back. The framing is drawn live and kept once, when the fingers lift.
 */
@Composable
internal fun FramingStage(context: StageContext, modifier: Modifier = Modifier) {
    val scene = context.state.scenes.current?.scene ?: return
    val latest = rememberUpdatedState(context)
    val haptics = rememberNrHaptics()
    var live by remember(scene) { mutableStateOf<CardFraming?>(null) }

    Box(modifier.fillMaxSize()
        .pointerInput(scene) {
            framingGestures(FramingDrag(scene, scene.framing), haptics, { live = it }) { done ->
                latest.value.onAction(ForgeAction.Edit(CardEdit.Framing(done.x, done.y, done.zoom)))
            }
        }
        .pointerInput(scene) {
            detectTapGestures(onDoubleTap = {
                latest.value.onAction(ForgeAction.Edit(CardEdit.Framing(null, null, 1f)))
            }) { point ->
                val tool = toolAt(scene, point, size)

                if (tool != ForgeTool.FOND) latest.value.onAction(ForgeAction.Tool(tool))
            }
        }) {
        SceneCanvas(scene, framing = live)
        PictureOutline(scene, context.appearance)
    }
}

private suspend fun PointerInputScope.framingGestures(drag: FramingDrag, haptics: NrHaptics,
    onMove: (CardFraming) -> Unit, onEnd: (CardFraming) -> Unit) {
    val ratio = drag.scene.width.toFloat() / size.width

    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)

        val moved = followFraming(drag, ratio, haptics, onMove)

        if (moved && drag.scene.backdrop.hasPicture) onEnd(drag.framing)
    }
}

/**
 * The picture follows the fingers until they lift, [ratio] turning screen pixels into card pixels; a card without a
 * picture refuses once. True when the fingers panned or pinched.
 */
private suspend fun AwaitPointerEventScope.followFraming(drag: FramingDrag, ratio: Float, haptics: NrHaptics,
    onMove: (CardFraming) -> Unit): Boolean {
    var moved = false

    do {
        val event = awaitPointerEvent()
        val pan = event.calculatePan()
        val zoom = event.calculateZoom()

        if (pan != Offset.Zero || zoom != 1f) {
            when {
                drag.scene.backdrop.hasPicture -> {
                    drag.framing = drag.scene.backdrop.moved(drag.framing, pan.x * ratio, pan.y * ratio, zoom)
                    onMove(drag.framing)
                }
                !moved -> haptics.reject()
            }

            moved = true
            event.changes.forEach { it.consume() }
        }
    } while (event.changes.any { it.pressed })

    return moved
}
