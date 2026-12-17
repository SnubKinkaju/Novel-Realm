package com.novelrealm.mobile.core.designsystem.menu

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** Compact actions overlap the anchor, as in Mihon's DropdownMenu. A preview needs more room for its content. */
internal object MenuGeometry {
    val width = 196.dp
    val offset = DpOffset(NrSpace.sm, (-56).dp)
    val previewMinWidth = 192.dp
    val previewMaxWidth = 288.dp
    val compactHeight = 360.dp
    const val LARGE_TYPE = 1.8f
}

internal class NrMenuPosition(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
        popupContentSize: IntSize): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val end = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - width else anchorBounds.left
        val below = anchorBounds.bottom + margin
        val above = anchorBounds.top - margin - height
        val y = if (below + height <= windowSize.height - margin) below else above

        return IntOffset(end.coerceIn(margin, (windowSize.width - width - margin).coerceAtLeast(margin)),
            y.coerceIn(margin, (windowSize.height - height - margin).coerceAtLeast(margin)))
    }
}
