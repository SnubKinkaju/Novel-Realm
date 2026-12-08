// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.scroll

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastForEach
import com.novelrealm.mobile.core.designsystem.scroll.Scroller.STICKY_HEADER_KEY_PREFIX

internal class MeasuredListScrollMetrics(private val state: LazyListState) : ScrollIndicatorMetrics {
    private var sizes = IntArray(0)
    private var types = arrayOfNulls<Any>(0)
    private val typeSizes = HashMap<Any?, IntArray>()
    private var measuredSum = 0L
    private var measuredCount = 0
    private var estimatedSize = 0

    private var lastLayoutInfo: LazyListLayoutInfo? = null
    private var _scrollOffset = 0
    private var _contentSize = 0
    private var _viewportSize = 0

    override val scrollOffset: Int get() = sync().let { _scrollOffset }
    override val contentSize: Int get() = sync().let { _contentSize }
    override val viewportSize: Int get() = sync().let { _viewportSize }

    fun itemAt(offset: Int): Pair<Int, Int> {
        sync()

        var start = 0

        for (i in sizes.indices) {
            val size = sizeAt(i)

            if (start + size > offset || i == sizes.lastIndex) return i to (offset - start).coerceAtLeast(0)
            start += size
        }

        return 0 to 0
    }

    private fun sizeAt(index: Int) = sizes[index].takeIf { it != 0 } ?: estimatedSize

    private fun sync() {
        val layoutInfo = state.layoutInfo

        if (layoutInfo === lastLayoutInfo) return
        lastLayoutInfo = layoutInfo

        resize(layoutInfo.totalItemsCount)

        val spacing = layoutInfo.mainAxisItemSpacing
        layoutInfo.visibleItemsInfo.fastForEach { record(it.index, it.size + spacing, it.contentType) }
        // Estimate missing item sizes from repeated rows so a one-off header cannot set the estimate.
        estimatedSize = typeSizes.values.maxByOrNull { it[1] }?.takeIf { it[1] > 1 }?.let { it[0] / it[1] } ?: 0

        _viewportSize = layoutInfo.viewportSize.height

        val first = layoutInfo.visibleItemsInfo.fastFirstOrNull { !it.isStickyHeader }
            ?: layoutInfo.visibleItemsInfo.firstOrNull()
        if (first == null || (estimatedSize == 0 && measuredCount < sizes.size)) {
            _contentSize = 0
            _scrollOffset = 0

            return
        }

        val itemsSize = measuredSum + (sizes.size - measuredCount).toLong() * estimatedSize - spacing
        _contentSize = (layoutInfo.beforeContentPadding + itemsSize + layoutInfo.afterContentPadding)
            .coerceAtMost(Int.MAX_VALUE - 1L)
            .toInt()
        var start = 0

        for (i in 0..<first.index) start += sizeAt(i)

        val offset = start - first.offset
        _scrollOffset = if (layoutInfo.reverseLayout) _contentSize - _viewportSize - offset else offset
    }

    private fun resize(count: Int) {
        if (count == sizes.size) return

        for (i in count..<sizes.size) forget(i)
        sizes = sizes.copyOf(count)
        types = types.copyOf(count)
    }

    private fun record(index: Int, size: Int, type: Any?) {
        if (index !in sizes.indices || (sizes[index] == size && types[index] == type)) return
        forget(index)
        sizes[index] = size
        types[index] = type
        typeSizes.getOrPut(type) { IntArray(2) }.let {
            it[0] += size
            it[1]++
        }

        measuredSum += size
        measuredCount++
    }

    private fun forget(index: Int) {
        val size = sizes[index]

        if (size == 0) return
        typeSizes[types[index]]?.let {
            it[0] -= size
            it[1]--
        }

        measuredSum -= size
        measuredCount--
        sizes[index] = 0
    }
}

private val LazyListItemInfo.isStickyHeader: Boolean
    get() = (key as? String)?.startsWith(STICKY_HEADER_KEY_PREFIX) == true
