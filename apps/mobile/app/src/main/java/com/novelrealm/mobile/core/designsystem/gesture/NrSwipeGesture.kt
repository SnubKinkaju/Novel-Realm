package com.novelrealm.mobile.core.designsystem.gesture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import kotlin.math.min

enum class NrSwipeSide { Start, End }

private const val SWIPE_WIDTH_FRACTION = 0.30f

internal fun swipeThreshold(width: Float, limit: Float): Float = min(width * SWIPE_WIDTH_FRACTION, limit)

internal fun armedSide(offset: Float, threshold: Float): NrSwipeSide? = when {
    threshold <= 0f -> null
    offset >= threshold -> NrSwipeSide.Start
    offset <= -threshold -> NrSwipeSide.End
    else -> null
}

/** What the backdrop of a swipe shows: the side the row moves toward, and whether a release would commit. */
internal data class SwipeFace(val side: NrSwipeSide, val armed: Boolean)

internal fun swipeFace(offset: Float, threshold: Float): SwipeFace? = when {
    offset == 0f -> null
    else -> SwipeFace(if (offset > 0f) NrSwipeSide.Start else NrSwipeSide.End, abs(offset) >= threshold)
}

internal data class NrSwipeInput(val direction: Float, val leftEdge: Int, val rightEdge: Int,
    val allowed: (NrSwipeSide) -> Boolean)

internal data class NrSwipeCallbacks(val onMove: (Float) -> Unit, val onRelease: () -> Unit, val onCancel: () -> Unit)

internal suspend fun PointerInputScope.watchSwipe(input: NrSwipeInput, events: NrSwipeCallbacks) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val available = input.leftEdge.toFloat()..(size.width - input.rightEdge).toFloat()

        if (down.position.x !in available) return@awaitEachGesture

        val start = horizontalStart(down.id, input) ?: return@awaitEachGesture

        try {
            trackSwipe(down.id, start, input, events)
        } finally {
            events.onCancel()
        }
    }
}

private suspend fun AwaitPointerEventScope.trackSwipe(
    id: PointerId,
    start: Float,
    input: NrSwipeInput,
    events: NrSwipeCallbacks,
) {
    var distance = start
    var pressed = true
    events.onMove(distance * input.direction)

    while (pressed) {
        val change = nextSingleChange(id) ?: break
        distance += change.positionChange().x
        change.consume()
        events.onMove(distance * input.direction)
        pressed = change.pressed
    }

    if (!pressed) events.onRelease()
}

private suspend fun AwaitPointerEventScope.nextSingleChange(id: PointerId) =
    awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == id && !it.isConsumed }

private suspend fun AwaitPointerEventScope.horizontalStart(id: PointerId, input: NrSwipeInput): Float? {
    var total = Offset.Zero
    val slop = viewConfiguration.touchSlop

    var change = nextSingleChange(id)?.takeIf { it.pressed }

    while (change != null) {
        total += change.positionChange()

        if (maxOf(abs(total.x), abs(total.y)) > slop) {
            val side = if (total.x * input.direction > 0) NrSwipeSide.Start else NrSwipeSide.End
            val horizontal = abs(total.x) > abs(total.y) && input.allowed(side)

            if (horizontal) change.consume()

            return total.x.takeIf { horizontal }
        }

        change = nextSingleChange(id)?.takeIf { it.pressed }
    }

    return null
}
