package com.novelrealm.mobile.feature.novel.page

import androidx.compose.foundation.lazy.LazyListState
import com.novelrealm.client.model.ChapterResponse

private const val NO_CHAPTER = -1L

/** An index may refer to a different chapter if ordering changes while the filters are open. */
internal fun LazyListState.chapterPosition(chapterCount: Int): LongArray {
    val index = firstVisibleItemIndex
    val id = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key as? Long

    val headerCount = (layoutInfo.totalItemsCount - chapterCount).coerceAtLeast(0)

    return longArrayOf(id ?: NO_CHAPTER, index.toLong(), firstVisibleItemScrollOffset.toLong(), headerCount.toLong())
}

internal fun LazyListState.restoreChapterPosition(position: LongArray, chapters: List<ChapterResponse>) {
    val chapter = chapters.indexOfFirst { it.id == position[0] }
    val index = if (chapter >= 0 && position.size == 4) chapter + position.last().toInt() else position[1].toInt()

    requestScrollToItem(index, position[2].toInt())
}

/** How far the list glides to a chapter, in screens of rows: farther, it first jumps to that distance. */
private const val GLIDE_SCREENS = 2

/**
 * The chapters scroll under the top bar on a phone, so the chapter stops [barInset] lower to stay visible. A glide
 * across thousands of rows would be slow and uneven, so the list jumps to a short distance from the chapter, then
 * glides the rest; under reduced motion it only jumps.
 */
internal suspend fun LazyListState.locateChapter(index: Int, chapterCount: Int, barInset: Int, glide: Boolean) {
    val headerCount = (layoutInfo.totalItemsCount - chapterCount).coerceAtLeast(0)
    val hidden = (barInset - layoutInfo.beforeContentPadding).coerceAtLeast(0)
    val target = index + headerCount

    if (!glide) {
        scrollToItem(target, -hidden)

        return
    }

    glideStart(firstVisibleItemIndex, target, layoutInfo.visibleItemsInfo.size)?.let { scrollToItem(it) }
    animateScrollToItem(target, -hidden)
}

/** The row to jump to before gliding from [first] to [target], or null when [target] is close enough already. */
internal fun glideStart(first: Int, target: Int, visibleRows: Int): Int? {
    val reach = visibleRows.coerceAtLeast(1) * GLIDE_SCREENS

    return when {
        target - first > reach -> target - reach
        first - target > reach -> target + reach
        else -> null
    }
}
