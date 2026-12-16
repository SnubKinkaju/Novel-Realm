// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, presentation-core/src/main/java/tachiyomi/presentation/core/components/
// WheelPicker.kt.
// Modified for Novel Realm: the text wheel alone, without the number wheel and its manual input, which no screen
// offers; its items, first item and size in one spec; the kit's spacing and haptics.
package com.novelrealm.mobile.core.designsystem.picker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import kotlin.math.absoluteValue
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

private const val ROW_COUNT = 3
private const val CENTER_ALPHA = 1.2f
private const val EDGE_ALPHA = 0.2f
private const val SELECTION_ALPHA = 0.2f

/** The [items] of a wheel, the one at [startIndex] selected first, in a wheel of [size] showing three rows. */
@Immutable
data class WheelSpec(val items: List<String>, val startIndex: Int = 0, val size: DpSize = DpSize(128.dp, 128.dp))

/** Mihon's wheel of texts: the row that snaps in the middle is the selection, told to [onSelect]. */
@Composable
fun WheelTextPicker(spec: WheelSpec, onSelect: (index: Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState(spec.startIndex)
    val changed by rememberUpdatedState(onSelect)
    val size = spec.size

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemScrollOffset }
            .mapNotNull { listState.snappedItemIndex() }
            .distinctUntilChanged()
            .collectLatest {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                changed(it)
            }
    }

    Box(modifier.height(size.height).width(size.width), contentAlignment = Alignment.Center) {
        SelectionBackground(size)
        LazyColumn(state = listState,
            contentPadding = PaddingValues(vertical = size.height / ROW_COUNT * ((ROW_COUNT - 1) / 2)),
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)) {
            itemsIndexed(spec.items) { index, item ->
                Box(Modifier.height(size.height / ROW_COUNT).width(size.width)
                    .alpha(listState.animatedAlpha(index)), contentAlignment = Alignment.Center) {
                    Text(item, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SelectionBackground(size: DpSize) {
    Surface(Modifier.size(size.width, size.height / ROW_COUNT), shape = RoundedCornerShape(NrSpace.md),
        color = MaterialTheme.colorScheme.primary.copy(alpha = SELECTION_ALPHA),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {}
}

private fun LazyListState.snapOffsetForItem(itemInfo: LazyListItemInfo): Int {
    val end = layoutInfo.let { it.viewportEndOffset - it.afterContentPadding }

    return (end - itemInfo.size) / 2
}

private fun LazyListState.distanceToSnapForIndex(index: Int): Int {
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return 0

    return itemInfo.offset - snapOffsetForItem(itemInfo)
}

private fun LazyListState.animatedAlpha(index: Int): Float {
    val distance = distanceToSnapForIndex(index).absoluteValue
    val row = layoutInfo.viewportSize.height.toFloat() / ROW_COUNT

    return if (distance in 0..row.toInt()) CENTER_ALPHA - distance / row else EDGE_ALPHA
}

private fun LazyListState.snappedItemIndex(): Int? =
    layoutInfo.visibleItemsInfo.maxByOrNull { animatedAlpha(it.index) }?.index
