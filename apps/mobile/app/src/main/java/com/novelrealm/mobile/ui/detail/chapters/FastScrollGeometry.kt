package com.novelrealm.mobile.ui.detail.chapters

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import kotlin.math.abs
import kotlin.math.roundToInt

/** The least travel kept for the thumb and for the list, so that no division is by zero. */
private const val MINIMUM_TRAVEL = 1f

data class ScrollTarget(val index: Int, val offset: Int)

/**
 * The travel of the fast scroll thumb, estimated in pixels rather than in items: the extent of the list is the average
 * size of the items on screen times their count. The thumb thus aims at a continuous position, where an estimate by
 * index would make the list jump from chapter to chapter.
 *
 * Compose knows nothing of the size of the items it has not composed. The chapter rows being regular, the estimate
 * settles as soon as the list shows chapters, which is the only time the thumb shows.
 */
data class FastScrollGeometry(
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
fun LazyListLayoutInfo.averageItemSize(): Float {
    val items = visibleItemsInfo
    if (items.isEmpty()) return 0f

    val first = items.first()
    val last = items.last()
    val laidOutArea = (last.offset + last.size) - first.offset
    val laidOutCount = abs(last.index - first.index) + 1

    return laidOutArea.toFloat() / laidOutCount
}
