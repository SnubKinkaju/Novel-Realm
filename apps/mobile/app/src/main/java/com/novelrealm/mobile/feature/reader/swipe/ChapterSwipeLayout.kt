package com.novelrealm.mobile.feature.reader.swipe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlin.math.abs
import kotlin.math.roundToInt

/** [content] receives the modifier that shifts the page with the finger. */
@Composable
fun ChapterSwipeLayout(
    swipe: ChapterSwipe,
    state: ChapterSwipeState,
    modifier: Modifier = Modifier,
    content: @Composable (offset: Modifier) -> Unit,
) =
    materialAppearance().ChapterSwipeLayout(swipe, state, modifier, content)

@Composable
fun NrAppearance.ChapterSwipeLayout(
    swipe: ChapterSwipe,
    state: ChapterSwipeState,
    modifier: Modifier = Modifier,
    content: @Composable (offset: Modifier) -> Unit,
) {
    val appearance = this

    val motion = appearance.motion
    val haptics = rememberNrHaptics()
    val offset by animateFloatAsState(
        targetValue = state.target,
        animationSpec = if (state.isDragging) snap() else motion.controlSpring(),
        label = "swipeOffset",
    )

    val hasPrevious = swipe.previous != null
    val hasNext = swipe.next != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = swipe.enabled,
                state = rememberDraggableState { delta ->
                    val before = abs(state.target)
                    state.drag(delta, hasPrevious, hasNext)

                    val available = if (state.target < 0f) hasNext else hasPrevious

                    if (available && before < state.thresholdPx &&
                        abs(state.target) >= state.thresholdPx) haptics.tick()
                },
                onDragStopped = { state.release(hasPrevious, hasNext)?.let(swipe.onOpen) },
            ),
    ) {
        content(Modifier.offset { IntOffset(offset.roundToInt(), 0) })
        SwipeHintIndicator(offset = offset, thresholdPx = state.thresholdPx, swipe = swipe, owner = appearance)
    }
}
