package com.novelrealm.mobile.core.designsystem.lift

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp

/** How much larger than its place in the grid the lifted element grows, as on Instagram and iOS. */
internal const val LIFT_SCALE = 1.25f

/**
 * What the placement needs, in pixels of the window: where the element sat, the area clear of the system bars, the
 * size of the menu, and the gap between the element and the menu.
 */
internal data class LiftFrame(val origin: Rect, val safe: Rect, val menu: Size, val gap: Float)

/** Where the lifted element and its menu go; [menuBelow] says which side of the element the menu opens on. */
internal data class LiftPlacement(val card: Rect, val menu: Rect, val menuBelow: Boolean)

/**
 * The lifted element is centred across the screen, [LIFT_SCALE] times larger, and stays as near its place as the
 * screen lets it; its menu opens under it, above it when there is no room under, and the element moves up, then
 * shrinks, when neither side has room.
 */
internal fun placeLift(frame: LiftFrame): LiftPlacement {
    val safe = frame.safe
    val ratio = frame.origin.height / frame.origin.width.coerceAtLeast(1f)
    val width = minOf(frame.origin.width * LIFT_SCALE, safe.width)
    val room = (safe.height - frame.menu.height - frame.gap).coerceAtLeast(0f)
    val card = Size(width, width * ratio).fitHeight(room)
    val left = safe.center.x - card.width / 2
    val top = (frame.origin.center.y - card.height / 2).coerceIn(safe.top, safe.bottom - card.height)
    val below = top + card.height + frame.gap + frame.menu.height <= safe.bottom
    val above = top - frame.gap - frame.menu.height >= safe.top
    val cardTop = if (below || above) top else safe.bottom - frame.menu.height - frame.gap - card.height
    val cardRect = Rect(Offset(left, cardTop), card)

    return LiftPlacement(cardRect, menuRect(cardRect, frame, below || !above), below || !above)
}

private fun Size.fitHeight(limit: Float): Size =
    if (height <= limit || height <= 0f) this else Size(width * limit / height, limit)

private fun menuRect(card: Rect, frame: LiftFrame, below: Boolean): Rect {
    val safe = frame.safe
    val left = (card.center.x - frame.menu.width / 2)
        .coerceIn(safe.left, (safe.right - frame.menu.width).coerceAtLeast(safe.left))
    val top = if (below) card.bottom + frame.gap else card.top - frame.gap - frame.menu.height

    return Rect(Offset(left, top), frame.menu)
}

/**
 * The part of the lifted element to draw, in its own pixels at its lifted [size]: all of it once risen, and only what
 * its place [NrLift.shown] when home, so that it neither covers the bar that hid the rest nor jumps as it lands.
 */
internal fun liftClip(lift: NrLift, size: Size, travel: Float): Rect {
    val scale = lift.origin.width / size.width.coerceAtLeast(1f)
    val shown = lift.shown.translate(-lift.origin.left, -lift.origin.top)
    val home = Rect(shown.left / scale, shown.top / scale, shown.right / scale, shown.bottom / scale)

    return lerp(home, Rect(Offset.Zero, size), travel.coerceIn(0f, 1f))
}
