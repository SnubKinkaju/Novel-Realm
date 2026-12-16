// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the scroll to a chapter of app/src/main/java/eu/kanade/presentation/manga/
// MangaScreen.kt.
// Modified for Novel Realm: the glide of the novel page of main, ChapterListPosition, over the rows of the phone.
package com.novelrealm.mobile.feature.novel.page

import androidx.compose.foundation.lazy.LazyListState

/** How far the list glides to a chapter, in screens of rows: farther, it first jumps to that distance. */
private const val GLIDE_SCREENS = 2

/**
 * The chapters scroll under the top bar on a phone, so the chapter stops [barInset] lower to stay visible. A glide
 * across thousands of rows would be slow and uneven, so the list jumps to a short distance from the chapter, then
 * glides the rest; under reduced motion it only jumps. [index] counts the rows of the list, [rowCount] of them, which
 * the header's items precede.
 */
internal suspend fun LazyListState.locateChapter(index: Int, rowCount: Int, barInset: Int, glide: Boolean) {
    val headerCount = (layoutInfo.totalItemsCount - rowCount).coerceAtLeast(0)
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
