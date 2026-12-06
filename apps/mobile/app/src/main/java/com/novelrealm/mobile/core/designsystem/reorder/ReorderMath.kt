package com.novelrealm.mobile.core.designsystem.reorder

/** A laid-out row of a reorderable list: its index and its extent along the scroll axis, in pixels. */
data class ReorderSlot(val index: Int, val top: Int, val size: Int) {
    val center: Float get() = top + size / 2f
}

/** The edges of the viewport, and how close to one the dragged row starts the list scrolling, in pixels. */
data class ReorderEdges(val start: Float, val end: Float, val threshold: Float)

/**
 * The index the dragged row, now spanning [top] to [top] + [size], should take: it passes a neighbour once its leading
 * edge crosses that neighbour's center, and passes several at once when a fast drag crosses them in one event.
 */
fun reorderTarget(current: Int, top: Float, size: Int, slots: List<ReorderSlot>): Int {
    val bottom = top + size
    val below = slots.filter { it.index > current && it.center < bottom }.maxOfOrNull { it.index }
    val above = slots.filter { it.index < current && it.center > top }.minOfOrNull { it.index }

    return below ?: above ?: current
}

fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this

    return toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * The pixels to scroll this frame while the dragged row, spanning [top] to [bottom], sits within the threshold of an
 * edge: negative towards the start, positive towards the end, faster the deeper it goes, up to [maxStep].
 */
fun autoScrollStep(top: Float, bottom: Float, edges: ReorderEdges, maxStep: Float): Float {
    if (edges.threshold <= 0f) return 0f

    val towardsStart = (edges.start + edges.threshold - top).coerceIn(0f, edges.threshold)
    val towardsEnd = (bottom - (edges.end - edges.threshold)).coerceIn(0f, edges.threshold)

    return (towardsEnd - towardsStart) / edges.threshold * maxStep
}
