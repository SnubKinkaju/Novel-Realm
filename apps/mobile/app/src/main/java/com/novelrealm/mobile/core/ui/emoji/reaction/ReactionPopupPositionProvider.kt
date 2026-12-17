package com.novelrealm.mobile.core.ui.emoji.reaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import com.novelrealm.mobile.core.designsystem.spacing.NrEmojiGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import kotlin.math.roundToInt

/** Below this distance from the top of the window, the popup would hide under the top bar: it goes below instead. */
private val MinimumTop = NrEmojiGeometry.minimumTop

/**
 * What a reaction popup points at, in pixels of the window: a point, and the half height of what is there, a line of
 * text under the finger or a pill. The popup sits above it, or below it near the top of the window.
 */
@Immutable
data class ReactionAnchor(val x: Int, val y: Int, val halfHeight: Int)

/** The distances of a reaction popup, in pixels: to its anchor, to the sides of the window, and to its top. */
data class PopupMargins(val gap: Int, val edge: Int, val minTop: Int)

/**
 * Centres the popup on its anchor, inside the window, above the anchor or below it when there is no room above.
 * Without an anchor it points at the composable that holds the popup.
 */
class ReactionPopupPositionProvider(
    private val anchor: ReactionAnchor?,
    private val margins: PopupMargins,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val point = anchor ?: ReactionAnchor(anchorBounds.center.x, anchorBounds.center.y, anchorBounds.height / 2)
        val rightmost = (windowSize.width - popupContentSize.width - margins.edge).coerceAtLeast(margins.edge)
        val x = (point.x - popupContentSize.width / 2).coerceIn(margins.edge, rightmost)
        val above = point.y - point.halfHeight - margins.gap - popupContentSize.height
        val y = if (above >= margins.minTop) above else point.y + point.halfHeight + margins.gap

        return IntOffset(x, y)
    }
}

@Composable
fun rememberReactionPopupPosition(anchor: ReactionAnchor?): ReactionPopupPositionProvider {
    val density = LocalDensity.current

    return remember(anchor, density) {
        with(density) {
            val margins = PopupMargins(NrSpace.sm.roundToPx(), NrSpace.sm.roundToPx(), MinimumTop.roundToPx())

            ReactionPopupPositionProvider(anchor, margins)
        }
    }
}

/** The anchor of a composable: the centre of its bounds in the window, and half its height. */
fun LayoutCoordinates.toReactionAnchor(): ReactionAnchor {
    val bounds = boundsInWindow()

    return ReactionAnchor(bounds.center.x.roundToInt(), bounds.center.y.roundToInt(), (bounds.height / 2).roundToInt())
}
