// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.reorder

import androidx.compose.animation.core.animate
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val SCROLL_THRESHOLD = 48.dp

private val SCROLL_STEP = 12.dp

/** How the state reaches the list it reorders, and what it does once a row is dropped elsewhere. */
internal class NrReorderHost(val list: LazyListState, val scope: CoroutineScope, val haptics: NrHaptics,
    val onDrop: (from: Int, to: Int) -> Unit)

/** How close to an edge, in pixels, the held row starts the list scrolling, and how fast it scrolls per frame there. */
internal class NrReorderScroll(val threshold: Float, val step: Float)

/**
 * The live order of a [androidx.compose.foundation.lazy.LazyColumn] whose items are exactly [items]: the held row
 * follows the finger, the others take their new places as it crosses them, and the new order is reported once, on the
 * drop. The state works in viewport coordinates so that the held row stays under the finger while the list scrolls.
 */
@Stable
class NrReorderState<T : Any> internal constructor(
    private val host: NrReorderHost,
    private val keyOf: (T) -> Any,
    private val edge: NrReorderScroll,
) {
    var items by mutableStateOf<List<T>>(emptyList())
        private set
    var dragged by mutableStateOf<Any?>(null)
        private set
    private var dropped by mutableStateOf<Any?>(null)
    private var anchor = 0f
    private var delta by mutableFloatStateOf(0f)
    private var settle by mutableFloatStateOf(0f)
    private var origin = -1
    private var scrolling: Job? = null
    private var settling: Job? = null

    fun sync(source: List<T>) {
        if (dragged == null) items = source
    }

    fun raised(key: Any): Boolean = key == dragged || key == dropped

    fun offset(key: Any): Float = when (key) {
        dragged -> draggedInfo()?.let { anchor + delta - it.offset } ?: 0f
        dropped -> settle
        else -> 0f
    }

    internal fun start(key: Any) {
        if (dragged != null) return

        val info = host.list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return

        settling?.cancel()
        dropped = null
        origin = info.index
        anchor = info.offset.toFloat()
        delta = 0f
        dragged = key
        host.haptics.tick()
        scrolling = host.scope.launch { autoScroll() }
    }

    internal fun drag(key: Any, by: Float) {
        if (dragged != key) return

        delta += by
        follow()
    }

    internal fun end(key: Any) {
        if (dragged != key) return

        val to = items.indexOfFirst { keyOf(it) == key }
        val from = origin
        val left = offset(key)

        scrolling?.cancel()
        settle = left
        dropped = key
        dragged = null
        settling = host.scope.launch {
            animate(left, 0f) { value, _ -> settle = value }
            dropped = null
        }

        if (to >= 0 && to != from) host.onDrop(from, to)
    }

    private fun draggedInfo(): LazyListItemInfo? =
        host.list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == dragged }

    private fun follow() {
        val info = draggedInfo() ?: return
        val current = items.indexOfFirst { keyOf(it) == dragged }

        if (info.index != current) return

        val slots = host.list.layoutInfo.visibleItemsInfo.filter { it.key != dragged }
            .map { ReorderSlot(it.index, it.offset, it.size) }

        val target = reorderTarget(current, anchor + delta, info.size, slots)

        if (target != current) move(current, target)
    }

    private fun move(from: Int, to: Int) {
        val list = host.list
        val first = list.firstVisibleItemIndex

        if (from == first || to == first) list.requestScrollToItem(first, list.firstVisibleItemScrollOffset)

        items = items.moved(from, to)
        host.haptics.tick()
    }

    private suspend fun CoroutineScope.autoScroll() {
        while (isActive && dragged != null) {
            withFrameNanos { }

            val info = draggedInfo() ?: continue
            val layout = host.list.layoutInfo
            val top = anchor + delta
            val edges = ReorderEdges(layout.viewportStartOffset.toFloat(), layout.viewportEndOffset.toFloat(),
                edge.threshold)

            val step = autoScrollStep(top, top + info.size, edges, edge.step)

            if (step != 0f && host.list.dispatchRawDelta(step) != 0f) follow()
        }
    }
}

@Composable
fun <T : Any> rememberNrReorderState(source: List<T>, list: LazyListState, keyOf: (T) -> Any,
    onDrop: (from: Int, to: Int) -> Unit): NrReorderState<T> {
    val scope = rememberCoroutineScope()
    val haptics = rememberNrHaptics()
    val drop by rememberUpdatedState(onDrop)
    val density = LocalDensity.current
    val state = remember(list, scope, haptics, density) {
        val host = NrReorderHost(list, scope, haptics) { from, to -> drop(from, to) }
        val edge = with(density) { NrReorderScroll(SCROLL_THRESHOLD.toPx(), SCROLL_STEP.toPx()) }

        NrReorderState(host, keyOf, edge).also { it.sync(source) }
    }

    LaunchedEffect(state, source) { state.sync(source) }

    return state
}
