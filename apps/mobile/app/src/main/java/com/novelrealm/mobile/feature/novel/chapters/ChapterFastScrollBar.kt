package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val ThumbLength = 48.dp
private val ThumbThickness = 10.dp

/** Lifts the thumb off the edge and widens the area that grabs it. */
private val ThumbPadding = 8.dp

private const val THUMB_FADE_DELAY_MILLIS = 1500L
private const val THUMB_FADE_OUT_MILLIS = 300
private const val ROUND_PERCENT = 50

/** The least travel kept for the thumb and for the list, so that no division is by zero. */
private const val MINIMUM_TRAVEL = 1f

/**
 * A thumb of fixed size floats over the list and reserves no room. The drag works in deltas, so the thumb never jumps
 * under the finger, and only the thumb grabs: a strip the height of the list would steal the taps meant for the rows.
 *
 * @param isChapterKey recognizes a chapter by its item key. The thumb stays hidden until a chapter is at the top, so
 *   that it does not float over the cover of the novel.
 */
@Composable
fun ChapterFastScrollBar(
    listState: LazyListState,
    isChapterKey: (Any) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = listState.layoutInfo

    if (layoutInfo.visibleItemsInfo.isEmpty() || layoutInfo.totalItemsCount == 0) return

    var trackArea by remember { mutableFloatStateOf(0f) }
    val geometry = FastScrollGeometry(
        averageItemSize = layoutInfo.averageItemSize(),
        itemCount = layoutInfo.totalItemsCount,
        trackArea = trackArea,
        thumbLength = with(LocalDensity.current) { ThumbLength.toPx() },
    )

    var isDragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val listOffset = geometry.thumbOffsetFor(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
    val thumbOffset = if (isDragging) dragOffset else listOffset
    val currentGeometry by rememberUpdatedState(geometry)

    val draggableState = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceIn(0f, currentGeometry.trackLength)
        currentGeometry.scrollTargetFor(dragOffset)?.let { listState.requestScrollToItem(it.index, it.offset) }
    }

    val alpha = rememberThumbAlpha(
        allowed = layoutInfo.showsThumb(isChapterKey),
        active = listState.isScrollInProgress || isDragging,
    )

    val visible = alpha.value > 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .onSizeChanged { trackArea = it.height.toFloat() },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, thumbOffset.roundToInt()) }
                .thumbDrag(
                    enabled = visible && !listState.isScrollInProgress,
                    state = draggableState,
                    onStart = {
                        dragOffset = listOffset
                        isDragging = true
                    },
                    onStop = { isDragging = false },
                )
                .excludeSystemGestures(visible)
                .height(ThumbLength)
                .padding(horizontal = ThumbPadding)
                .width(ThumbThickness)
                .alpha(alpha.value)
                .background(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(ROUND_PERCENT)),
        )
    }
}

private fun LazyListLayoutInfo.showsThumb(isChapterKey: (Any) -> Boolean): Boolean =
    averageItemSize() > 0f && visibleItemsInfo.size < totalItemsCount && isChapterKey(visibleItemsInfo.first().key)

/** Not grabbable while the list scrolls by itself: the thumb would be caught in the middle of a fling. */
private fun Modifier.thumbDrag(
    enabled: Boolean,
    state: DraggableState,
    onStart: () -> Unit,
    onStop: () -> Unit,
): Modifier = if (enabled) {
    draggable(
        state = state,
        orientation = Orientation.Vertical,
        onDragStarted = { onStart() },
        onDragStopped = { onStop() },
    )
} else {
    this
}

/** With gesture navigation, dragging the thumb near the edge would otherwise go back. */
private fun Modifier.excludeSystemGestures(enabled: Boolean): Modifier =
    if (enabled) systemGestureExclusion() else this

@Composable
private fun rememberThumbAlpha(allowed: Boolean, active: Boolean): Animatable<Float, AnimationVector1D> {
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(allowed, active) {
        when {
            !allowed -> alpha.animateTo(0f, tween(THUMB_FADE_OUT_MILLIS))
            active -> alpha.snapTo(1f)
            else -> {
                alpha.snapTo(1f)
                delay(THUMB_FADE_DELAY_MILLIS)
                alpha.animateTo(0f, tween(THUMB_FADE_OUT_MILLIS))
            }
        }
    }

    return alpha
}

internal data class ScrollTarget(val index: Int, val offset: Int)

/**
 * The travel of the fast scroll thumb, estimated in pixels rather than in items: the extent of the list is the average
 * size of the items on screen times their count. The thumb thus aims at a continuous position, where an estimate by
 * index would make the list jump from chapter to chapter.
 *
 * Compose knows nothing of the size of the items it has not composed. The chapter rows being regular, the estimate
 * settles as soon as the list shows chapters, which is the only time the thumb shows.
 */
internal data class FastScrollGeometry(
    val averageItemSize: Float,
    val itemCount: Int,
    val trackArea: Float,
    val thumbLength: Float,
) {
    val trackLength: Float get() = (trackArea - thumbLength).coerceAtLeast(MINIMUM_TRAVEL)

    private val extraScroll: Float get() = (averageItemSize * itemCount - trackArea).coerceAtLeast(MINIMUM_TRAVEL)

    fun thumbOffsetFor(firstVisibleIndex: Int, firstVisibleOffset: Int): Float {
        val scrolled = firstVisibleIndex * averageItemSize + firstVisibleOffset

        return (scrolled / extraScroll).coerceIn(0f, 1f) * trackLength
    }

    /**
     * The item to show at the top and the offset in pixels within it, which makes the slide continuous. Null while no
     * item has a size to estimate from.
     */
    fun scrollTargetFor(thumbOffset: Float): ScrollTarget? {
        if (averageItemSize <= 0f) return null

        val target = (thumbOffset / trackLength).coerceIn(0f, 1f) * extraScroll
        val index = (target / averageItemSize).toInt().coerceIn(0, itemCount - 1)
        val offset = (target - index * averageItemSize).roundToInt().coerceAtLeast(0)

        return ScrollTarget(index = index, offset = offset)
    }
}

/** Measured on the items on screen, the only size Compose knows of a lazy list. */
private fun LazyListLayoutInfo.averageItemSize(): Float {
    val items = visibleItemsInfo

    if (items.isEmpty()) return 0f

    val first = items.first()
    val last = items.last()
    val laidOutArea = (last.offset + last.size) - first.offset
    val laidOutCount = abs(last.index - first.index) + 1

    return laidOutArea.toFloat() / laidOutCount
}
