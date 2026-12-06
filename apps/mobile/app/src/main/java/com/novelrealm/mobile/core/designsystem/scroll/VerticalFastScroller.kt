// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scroll

import android.view.ViewConfiguration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMaxBy
import com.novelrealm.mobile.core.designsystem.scroll.Scroller.STICKY_HEADER_KEY_PREFIX
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.sample

/** Sticky headers need keys starting with [STICKY_HEADER_KEY_PREFIX] for the thumb's position estimate. */
@Composable
fun VerticalFastScroller(listState: LazyListState, modifier: Modifier = Modifier, topContentPadding: Dp = 0.dp,
    content: @Composable () -> Unit) {
    VerticalFastScroller(listState, FastScrollerOptions(topContentPadding = topContentPadding), modifier, content)
}

@Composable
fun VerticalFastScroller(listState: LazyListState, options: FastScrollerOptions, modifier: Modifier = Modifier,
    content: @Composable () -> Unit) {
    val style = options.thumbStyle(8.dp)
    val position = remember(listState) { ListThumbPosition(listState) }
    FastScrollerLayout(
        modifier = modifier,
        content = content,
        scroller = {
            FastScrollerThumb(
                position = position,
                state = listState,
                thumbAllowed = options.thumbAllowed,
                style = style,
            )
        },
    )
}

@Composable
fun VerticalGridFastScroller(state: LazyGridState, modifier: Modifier = Modifier,
    options: FastScrollerOptions = FastScrollerOptions(), content: @Composable () -> Unit) {
    val style = options.thumbStyle(0.dp)
    val position = remember(state) { GridThumbPosition(state) }
    FastScrollerLayout(
        modifier = modifier,
        content = content,
        scroller = {
            FastScrollerThumb(
                position = position,
                state = state,
                thumbAllowed = options.thumbAllowed,
                style = style,
            )
        },
    )
}

@Composable
private fun FastScrollerLayout(
    scroller: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(content, scroller),
        modifier = modifier,
    ) { (contentMeasurables, scrollerMeasurables), constraints ->
        val contentPlaceables = contentMeasurables.fastMap { it.measure(constraints) }
        val contentHeight = contentPlaceables.fastMaxBy { it.height }?.height ?: 0
        val contentWidth = contentPlaceables.fastMaxBy { it.width }?.width ?: 0

        val scrollerConstraints = Constraints(
            maxWidth = constraints.maxWidth,
            minHeight = contentHeight,
            maxHeight = contentHeight,
        )

        val scrollerPlaceables = scrollerMeasurables.fastMap { it.measure(scrollerConstraints) }
        val scrollerWidth = scrollerPlaceables.fastMaxBy { it.width }?.width ?: 0

        layout(contentWidth, contentHeight) {
            contentPlaceables.fastForEach {
                it.place(0, 0)
            }

            scrollerPlaceables.fastForEach {
                it.placeRelative(contentWidth - scrollerWidth, 0)
            }
        }
    }
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun FastScrollerThumb(
    position: ThumbPosition,
    state: ScrollableState,
    thumbAllowed: () -> Boolean,
    style: ScrollerStyle,
) {
    val drag = rememberThumbDragState(position)
    val dragging by drag.interaction.collectIsDraggedAsState()
    LaunchedEffect(drag, dragging) {
        if (dragging) snapshotFlow { drag.offset }.collectLatest { offset ->
            position.scrollTo(position.proportionAt(offset))
            drag.reveal()
        }
    }

    val alpha = rememberThumbAlpha(drag.events, thumbAllowed())
    val visible by remember(alpha) { derivedStateOf { alpha.value > 0f } }
    val enabled = visible && !state.isScrollInProgress
    val input = rememberDraggableState { delta ->
        drag.offset = (drag.offset + delta).coerceIn(position.trackTop, position.trackTop + position.trackHeight)
    }

    Box(
        modifier = Modifier
            .thumbTrack(position, style, drag, dragging)
            .draggable(
                state = input,
                interactionSource = drag.interaction,
                enabled = enabled,
                orientation = Orientation.Vertical,
                onDragStarted = { drag.offset = position.thumbOffsetY },
            )
            .then(if (enabled && !dragging) Modifier.systemGestureExclusion() else Modifier)
            .height(ThumbLength)
            .padding(horizontal = style.horizontalPadding)
            .padding(end = style.endContentPadding)
            .width(ThumbThickness)
            .graphicsLayer { this.alpha = alpha.value }
            .background(color = style.thumbColor, shape = ThumbShape),
    )
}

private fun Modifier.thumbTrack(
    position: ThumbPosition,
    style: ScrollerStyle,
    drag: ThumbDragState,
    dragging: Boolean,
) = layout { measurable, constraints ->
    val thumb = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(thumb.width, constraints.maxHeight) {
        val padding = ThumbTrackPadding(style.topContentPadding.toPx(), style.bottomContentPadding.toPx())

        if (position.update(constraints.maxHeight, padding, ThumbLength.toPx(), dragging)) {
            if (position.reveal) drag.reveal()

            val offset = if (dragging) drag.offset else position.thumbOffsetY
            thumb.place(0, offset.roundToInt())
        }
    }
}

@Composable
private fun rememberThumbDragState(position: ThumbPosition): ThumbDragState = remember(position) { ThumbDragState() }

@Stable
private class ThumbDragState {
    val interaction = MutableInteractionSource()
    var offset by mutableFloatStateOf(0f)
    private val scrolled = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val events = scrolled.asSharedFlow()

    fun reveal() { scrolled.tryEmit(Unit) }
}

private val ThumbLength = 48.dp
private val ThumbThickness = 12.dp
private val ThumbShape = RoundedCornerShape(ThumbThickness / 2)
private val ScrollBarVisibilityDuration = 2.seconds
private val ImmediateFadeOutAnimationSpec = tween<Float>(
    durationMillis = ViewConfiguration.getScrollBarFadeDuration(),
)


@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun rememberThumbAlpha(scrolled: SharedFlow<Unit>, allowed: Boolean): Animatable<Float, AnimationVector1D> {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(scrolled, allowed) {
        if (!allowed) {
            alpha.animateTo(0f, animationSpec = ImmediateFadeOutAnimationSpec)

            return@LaunchedEffect
        }

        scrolled.sample(0.1.seconds).collectLatest {
            alpha.snapTo(1f)
            delay(ScrollBarVisibilityDuration)
            alpha.animateTo(0f, animationSpec = ImmediateFadeOutAnimationSpec)
        }
    }

    return alpha
}

@Composable
private fun FastScrollerOptions.thumbStyle(horizontalPadding: Dp): ScrollerStyle {
    val primary = MaterialTheme.colorScheme.primary

    return ScrollerStyle(thumbColor.takeOrElse { primary }, topContentPadding, bottomContentPadding,
        endContentPadding, horizontalPadding)
}

private data class ScrollerStyle(val thumbColor: Color, val topContentPadding: Dp, val bottomContentPadding: Dp,
    val endContentPadding: Dp, val horizontalPadding: Dp)
