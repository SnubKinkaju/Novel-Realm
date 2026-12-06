package com.novelrealm.mobile.core.data.cardprint.arrangement

import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A rectangle of the card, in card pixels. */
internal data class LayerBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun shifted(dx: Float, dy: Float) = LayerBox(left + dx, top + dy, right + dx, bottom + dy)

    /** The same box, [scale] times as large, centred on ([x], [y]). */
    fun centred(x: Float, y: Float, scale: Float = 1f): LayerBox {
        val halfWidth = width * scale / 2f
        val halfHeight = height * scale / 2f

        return LayerBox(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
    }

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom

    fun grown(by: Float) = LayerBox(left - by, top - by, right + by, bottom + by)

    fun union(other: LayerBox) = LayerBox(min(left, other.left), min(top, other.top), max(right, other.right),
        max(bottom, other.bottom))
}

/** The lines a moving block snaps to: [vertical] lines at their x, [horizontal] lines at their y. */
internal data class SnapGuides(val vertical: List<Float>, val horizontal: List<Float>)

/** A block once snapped, and the guide it met on each axis, null on an axis where it met none. */
internal data class Snapped(val box: LayerBox, val x: Float?, val y: Float?)

private data class Hit(val guide: Float, val shift: Float)

/**
 * The rules of the blocks a finger moves: they stay inside the card's safe area, snap to its centre lines, its margins
 * and the edges of the other blocks, and scale within limits. Their place is kept as a share of the safe area, so that
 * a block keeps its place among the others when the ratio, and with it the safe area, changes.
 */
internal object CardArrangement {
    const val MIN_SCALE = 0.5f
    const val MAX_SCALE = 2.5f
    private const val MARGIN = 0.06f

    /**
     * The safe area: one margin on every side, a share of the card's shorter side, so that a block stops as far from
     * the top as from the edge on every ratio.
     */
    fun safeArea(card: LayerBox): LayerBox {
        val margin = min(card.width, card.height) * MARGIN

        return LayerBox(card.left + margin, card.top + margin, card.right - margin, card.bottom - margin)
    }

    /**
     * The part of a story the app showing it leaves uncovered, under its top bar and above its reply bar; null for a
     * format without such rows. A block may go past it: it is a guide, not a wall.
     */
    fun storyArea(card: LayerBox, safeTop: Int, safeBottom: Int): LayerBox? =
        if (safeTop <= 0 && safeBottom <= 0) null
        else LayerBox(card.left, card.top + safeTop, card.right, card.bottom - safeBottom)

    /**
     * The centre lines of the [card], the edges of its [safe] area and of the uncovered [story] rows, and the edges
     * and centres of the [others].
     */
    fun guides(card: LayerBox, safe: LayerBox, others: List<LayerBox>, story: LayerBox? = null) = SnapGuides(
        listOf(card.centerX, safe.left, safe.right) + others.flatMap { listOf(it.left, it.centerX, it.right) },
        listOf(card.centerY, safe.top, safe.bottom) + listOfNotNull(story?.top, story?.bottom) +
            others.flatMap { listOf(it.top, it.centerY, it.bottom) },
    )

    /** [box] moved onto the nearest guide within [reach] on each axis, by an edge or by its centre. */
    fun snap(box: LayerBox, guides: SnapGuides, reach: Float): Snapped {
        val x = nearest(listOf(box.left, box.centerX, box.right), guides.vertical, reach)
        val y = nearest(listOf(box.top, box.centerY, box.bottom), guides.horizontal, reach)

        return Snapped(box.shifted(x?.shift ?: 0f, y?.shift ?: 0f), x?.guide, y?.guide)
    }

    /** [box] moved the least to stand inside [safe]; centred on an axis where it is larger than the area. */
    fun clamp(box: LayerBox, safe: LayerBox): LayerBox =
        box.shifted(shiftInto(box.left, box.right, safe.left, safe.right),
            shiftInto(box.top, box.bottom, safe.top, safe.bottom))

    /** The [scale] a pinch may give [home], within the limits and no larger than the safe area. */
    fun scale(scale: Float, home: LayerBox, safe: LayerBox): Float {
        val room = min(safe.width / home.width, safe.height / home.height)
        val ceiling = max(MIN_SCALE, min(MAX_SCALE, room))

        return scale.coerceIn(MIN_SCALE, ceiling)
    }

    /** Where [home], the block where the template sets it, stands once [placement] applies in the [safe] area. */
    fun place(home: LayerBox, placement: LayerPlacement?, safe: LayerBox): LayerBox {
        placement ?: return home

        val share = placement.height?.takeIf { home.height > 0f }
        val scale = scale(share?.let { it * safe.height / home.height } ?: placement.scale, home, safe)
        val centred = home.centred(safe.left + safe.width * placement.x, safe.top + safe.height * placement.y, scale)

        return clamp(centred, safe)
    }

    /** The placement of a block standing at [box], [scale] times its template size, in the [safe] area. */
    fun placement(box: LayerBox, scale: Float, safe: LayerBox) =
        LayerPlacement((box.centerX - safe.left) / safe.width, (box.centerY - safe.top) / safe.height, scale)

    /**
     * Every block pinned where it stands, its size kept as a share of the [safe] area: what a change of ratio keeps
     * once a finger moved a block, so that the blocks keep their places among each other on the new card.
     */
    fun pinned(boxes: Map<CardLayer, LayerBox>, safe: LayerBox): Map<CardLayer, LayerPlacement> =
        boxes.mapValues { (_, box) -> placement(box, 1f, safe).copy(height = box.height / safe.height) }

    private fun nearest(edges: List<Float>, guides: List<Float>, reach: Float): Hit? =
        edges.flatMap { edge -> guides.map { Hit(it, it - edge) } }
            .filter { abs(it.shift) <= reach }
            .minByOrNull { abs(it.shift) }

    private fun shiftInto(start: Float, end: Float, low: Float, high: Float): Float = when {
        end - start > high - low -> (low + high) / 2f - (start + end) / 2f
        start < low -> low - start
        end > high -> high - end
        else -> 0f
    }
}
