// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scroll

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.roundToInt

internal abstract class ThumbPosition {
    var trackTop = 0f
        private set
    var trackHeight = 0f
        private set
    var thumbOffsetY = 0f
        private set
    var reveal = false
        private set
    protected var scrollRange = 0
        private set
    private var lastScrollOffset = -1

    protected abstract val indicator: ScrollIndicatorMetrics?
    protected abstract val afterContentPadding: Int
    protected abstract val isScrollInProgress: Boolean

    protected abstract suspend fun scrollToOffset(offset: Int)

    fun update(
        contentHeight: Int,
        padding: ThumbTrackPadding,
        thumbHeight: Float,
        isThumbDragged: Boolean,
    ): Boolean {
        reveal = false

        val current = indicator

        if (current == null || !current.canScroll()) return false

        val contentSize = current.contentSize
        val viewportSize = current.viewportSize
        val scrollOffset = current.scrollOffset

        scrollRange = contentSize - viewportSize
        trackTop = padding.top
        trackHeight = (contentHeight - padding.top - padding.bottom - afterContentPadding - thumbHeight)
            .coerceAtLeast(0f)
        if (!isThumbDragged) {
            thumbOffsetY = trackTop + trackHeight * (scrollOffset.toFloat() / scrollRange).coerceIn(0f, 1f)
            reveal = scrollOffset != lastScrollOffset && isScrollInProgress
        }

        lastScrollOffset = scrollOffset

        return true
    }

    fun proportionAt(offsetY: Float): Float {
        if (trackHeight == 0f) return 0f

        return ((offsetY - trackTop) / trackHeight).coerceIn(0f, 1f)
    }

    suspend fun scrollTo(proportion: Float) = scrollToOffset((proportion * scrollRange).roundToInt())
}

internal class ListThumbPosition(private val state: LazyListState) : ThumbPosition() {
    override val indicator = MeasuredListScrollMetrics(state)
    override val afterContentPadding get() = state.layoutInfo.afterContentPadding
    override val isScrollInProgress get() = state.isScrollInProgress

    override suspend fun scrollToOffset(offset: Int) {
        if (state.layoutInfo.totalItemsCount == 0) return

        val startOffset = if (state.layoutInfo.reverseLayout) scrollRange - offset else offset
        val (index, itemOffset) = indicator.itemAt(startOffset)
        state.scrollToItem(index = index, scrollOffset = itemOffset)
    }
}


internal interface ScrollIndicatorMetrics {
    val scrollOffset: Int
    val contentSize: Int
    val viewportSize: Int
}


internal data class ThumbTrackPadding(val top: Float, val bottom: Float)

private fun ScrollIndicatorMetrics.canScroll() =
    contentSize != Int.MAX_VALUE && viewportSize != Int.MAX_VALUE &&
        scrollOffset != Int.MAX_VALUE && contentSize > viewportSize
