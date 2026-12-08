package com.novelrealm.mobile.core.designsystem.lift

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val PRESSED_SCALE = 0.96f

/**
 * An element a long press lifts: [onClick] is its tap, [menuLabel] names its menu for TalkBack, and [actions] are the
 * actions of that menu offered on the element itself, so that they need no gesture.
 */
data class NrLiftTarget(
    val key: Any,
    val clickLabel: String,
    val onClick: () -> Unit,
    val menuLabel: String,
    val actions: List<CustomAccessibilityAction> = emptyList(),
)

/** Where the element sits; read when it lifts and as the finger moves. */
private class LiftAnchor {
    var coordinates: LayoutCoordinates? = null

    fun window(local: Offset): Offset? = coordinates?.takeIf { it.isAttached }?.localToWindow(local)

    /**
     * Lifts the whole element, the part a list or a bar hides included, and says which part shows: the bounds Compose
     * gives are clipped, and the copy would lift a slice of it.
     */
    fun lift(state: NrLiftState, key: Any) {
        val at = coordinates?.takeIf { it.isAttached } ?: return

        state.lift(key, Rect(at.localToWindow(Offset.Zero), at.size.toSize()), at.boundsInWindow())
    }
}

/**
 * A tap opens the element; a long press lifts it with a buzz, the element sinking a little while the finger holds, as
 * Instagram does. The finger then slides onto an action of the menu and lifts there to pick it. The element is hidden
 * while its lifted copy is shown, so it seems to leave the grid. The menu key of a keyboard lifts it too.
 */
@Composable
fun Modifier.nrLift(state: NrLiftState, target: NrLiftTarget): Modifier {
    val current by rememberUpdatedState(target)
    val haptics = rememberNrHaptics()
    val motion = materialAppearance().motion
    val scope = rememberCoroutineScope()
    val anchor = remember { LiftAnchor() }
    val sink = remember { Animatable(1f) }
    val lift = { anchor.lift(state, current.key) }

    val hooks = rememberUpdatedState(LiftHooks(
        onPress = { millis -> scope.sinkTo(sink, millis, motion) },
        onLift = {
            haptics.longPress()
            lift()
        }, onMove = { anchor.window(it)?.let(state::track) }, onRelease = state::release))

    return onGloballyPositioned { anchor.coordinates = it }
        .graphicsLayer {
            alpha = if (state.hides(current.key)) 0f else 1f
            scaleX = sink.value
            scaleY = sink.value
        }
        .onPreviewKeyEvent { event ->
            val menu = event.key == Key.Menu || event.key == Key.F10 && event.isShiftPressed

            if (menu && event.type == KeyEventType.KeyUp) lift()
            menu
        }
        .clickable(remember { MutableInteractionSource() }, ripple(), role = Role.Button,
            onClickLabel = target.clickLabel, onClick = target.onClick)
        .semantics {
            onLongClick(target.menuLabel) { lift(); true }
            customActions = target.actions
        }
        .pointerInput(Unit) { awaitEachGesture { liftGesture(hooks.value) } }
}

/** [onPress] gets the time a long press takes while the finger holds, and null once it lifts or the long press ends. */
private class LiftHooks(
    val onPress: (Long?) -> Unit,
    val onLift: () -> Unit,
    val onMove: (Offset) -> Unit,
    val onRelease: () -> Unit,
)

/**
 * The element sinks over the time a long press takes, which the owner of the device may lengthen, and comes back at
 * once when the finger leaves early.
 */
private fun CoroutineScope.sinkTo(sink: Animatable<Float, *>, millis: Long?, motion: NrMotion) {
    launch {
        if (motion == NrMotion.Full && millis != null) {
            sink.animateTo(PRESSED_SCALE, tween(millis.toInt()))
        } else {
            sink.snapTo(1f)
        }
    }
}

private suspend fun AwaitPointerEventScope.liftGesture(hooks: LiftHooks) {
    val down = awaitFirstDown(requireUnconsumed = false)

    hooks.onPress(viewConfiguration.longPressTimeoutMillis)

    val held = awaitLongPressOrCancellation(down.id)

    hooks.onPress(null)

    if (held == null) return

    held.consume()
    hooks.onLift()
    follow(held, hooks)
}

/**
 * Follows the finger that lifted the element until it lifts, keeping the list under it from scrolling. The finger
 * points at the menu only once it moved past the touch slop: the menu may open under a finger that stays still, which
 * would otherwise pick the action it rests on as it lifts.
 */
private suspend fun AwaitPointerEventScope.follow(held: PointerInputChange, hooks: LiftHooks) {
    var moved = false
    var change = nextChange(held)

    while (change != null && change.pressed) {
        moved = moved || (change.position - held.position).getDistance() > viewConfiguration.touchSlop

        if (moved) hooks.onMove(change.position)

        change = nextChange(held)
    }

    hooks.onRelease()
}

/** The next change of the [held] finger, consumed, or null once it is gone. */
private suspend fun AwaitPointerEventScope.nextChange(held: PointerInputChange): PointerInputChange? =
    awaitPointerEvent().changes.firstOrNull { it.id == held.id }?.also { it.consume() }
