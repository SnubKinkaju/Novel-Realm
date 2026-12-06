// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scroll

import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastForEach
import kotlin.math.max

internal class GridThumbPosition(private val state: LazyGridState) : ThumbPosition() {
    override val indicator = object : ScrollIndicatorMetrics {
        override val viewportSize get() = state.layoutInfo.viewportSize.height
        override val contentSize get() = with(state.layoutInfo) {
            val lines = (totalItemsCount + columns - 1) / columns
            (beforeContentPadding + lines.toLong() * averageLineSize() + afterContentPadding - mainAxisItemSpacing)
                .coerceIn(0, Int.MAX_VALUE - 1L).toInt()
        }

        override val scrollOffset get() = with(state.layoutInfo) {
            val offset = state.firstVisibleItemIndex / columns * averageLineSize() + state.firstVisibleItemScrollOffset

            if (reverseLayout) contentSize - viewportSize.height - offset else offset
        }
    }

    override val afterContentPadding get() = state.layoutInfo.afterContentPadding
    override val isScrollInProgress get() = state.isScrollInProgress

    override suspend fun scrollToOffset(offset: Int) {
        val layoutInfo = state.layoutInfo

        val reference = layoutInfo.visibleItemsInfo.fastFirstOrNull { it.row != -1 }
        val lineSize = layoutInfo.averageLineSize()

        if (reference == null || lineSize <= 0 || layoutInfo.totalItemsCount == 0) return

        val startOffset = if (layoutInfo.reverseLayout) scrollRange - offset else offset
        val line = startOffset / lineSize
        val index = (reference.index + (line - reference.row) * layoutInfo.columns)
            .coerceIn(0, layoutInfo.totalItemsCount - 1)
        state.scrollToItem(index = index, scrollOffset = startOffset - line * lineSize)
    }
}

private fun LazyGridLayoutInfo.averageLineSize(): Int {
    var totalSize = 0
    var lines = 0
    var row = -1
    var rowSize = 0
    visibleItemsInfo.fastForEach { item ->
        if (item.row == -1) return@fastForEach

        if (item.row != row) {
            if (row != -1) {
                totalSize += rowSize
                lines++
            }

            row = item.row
            rowSize = 0
        }

        rowSize = max(rowSize, item.size.height)
    }

    if (row != -1) {
        totalSize += rowSize
        lines++
    }

    return if (lines == 0) 0 else totalSize / lines + mainAxisItemSpacing
}

object Scroller {
    const val STICKY_HEADER_KEY_PREFIX = "sticky:"
}


private val LazyGridLayoutInfo.columns: Int
    get() = (visibleItemsInfo.maxOfOrNull { it.column + 1 } ?: 1).coerceAtLeast(1)
