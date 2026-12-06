package com.novelrealm.mobile.core.designsystem.pager

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * The pages keep a fixed height, the viewport less the pinned tabs, so that collapsing the header moves them instead
 * of measuring their lists again on every frame.
 */
@Composable
fun NrCollapsingPager(state: NrCollapsingState, slots: NrCollapsingSlots, bottomPadding: Dp,
    modifier: Modifier = Modifier) {
    val drag = rememberScrollableState { delta -> state.consume(delta) }
    Layout(
        contents = listOf(
            { Box(Modifier.scrollable(drag, Orientation.Vertical)) { slots.header() } },
            slots.tabs,
            { slots.pages(PaddingValues(bottom = bottomPadding)) },
        ),
        modifier = modifier.clipToBounds().nestedScroll(state.connection),
    ) { (header, tabs, pages), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(maxWidth = width)
        val headerPlaceable = header.first().measure(loose)
        val tabsPlaceable = tabs.firstOrNull()?.measure(loose)
        val tabsHeight = tabsPlaceable?.height ?: 0
        val pinned = slots.pinnedTop.roundToPx()
        val pagesHeight = (height - pinned - tabsHeight).coerceAtLeast(0)
        val pagesPlaceable = pages.first().measure(Constraints.fixed(width, pagesHeight))
        state.range = (headerPlaceable.height - pinned).coerceAtLeast(0).toFloat()

        layout(width, height) {
            val y = state.offset.coerceAtLeast(-state.range).roundToInt()
            headerPlaceable.place(0, y)
            tabsPlaceable?.place(0, y + headerPlaceable.height)
            pagesPlaceable.place(0, y + headerPlaceable.height + tabsHeight)
        }
    }
}

/**
 * The three parts of a collapsing page: [header] scrolls away first, [tabs] then pins at the top, and [pages] fill
 * the rest, each with its own list. [pinnedTop] is the height the header leaves visible once collapsed, the top bar
 * drawn over it.
 */
data class NrCollapsingSlots(
    val header: @Composable () -> Unit,
    val tabs: @Composable () -> Unit,
    val pages: @Composable (PaddingValues) -> Unit,
    val pinnedTop: Dp,
)
