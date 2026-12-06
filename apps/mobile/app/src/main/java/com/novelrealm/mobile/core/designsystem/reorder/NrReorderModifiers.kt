package com.novelrealm.mobile.core.designsystem.reorder

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex

private val placement = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)

/**
 * Places the row of [key] in a reorderable list: the other rows glide to their new places, while the held one skips
 * that animation and draws above them at the finger.
 */
fun Modifier.reorderableItem(item: LazyItemScope, state: NrReorderState<*>, key: Any): Modifier {
    val held = state.dragged == key

    return with(item) { animateItem(placementSpec = placement.takeUnless { held }) }
        .zIndex(if (state.raised(key)) 1f else 0f)
        .graphicsLayer { translationY = state.offset(key) }
}

/** Makes this element the handle that picks up the row of [key] as soon as it is dragged. */
fun Modifier.reorderHandle(state: NrReorderState<*>, key: Any, enabled: Boolean = true): Modifier =
    if (!enabled) this else pointerInput(state, key) {
        detectDragGestures(
            onDragStart = { state.start(key) },
            onDragEnd = { state.end(key) },
            onDragCancel = { state.end(key) },
        ) { change, amount ->
            change.consume()
            state.drag(key, amount.y)
        }
    }
