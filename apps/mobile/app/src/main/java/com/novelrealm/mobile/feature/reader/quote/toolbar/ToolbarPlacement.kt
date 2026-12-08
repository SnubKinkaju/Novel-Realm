package com.novelrealm.mobile.feature.reader.quote.toolbar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize

internal data class ToolbarSpacing(val gap: Float, val clearanceBelow: Float, val edgeMargin: Float)

internal data class ToolbarPlacement(val offset: Offset, val above: Boolean)

internal fun ToolbarSpacing.place(start: Rect, end: Rect, area: Size, toolbar: IntSize): ToolbarPlacement {
    val maxY = (area.height - toolbar.height).coerceAtLeast(0f)
    val above = start.top - gap - toolbar.height
    val below = end.bottom + clearanceBelow
    val y = when {
        above >= 0f -> above
        below <= maxY -> below
        else -> (start.bottom + clearanceBelow).coerceAtLeast(0f)
    }

    val x = (start.center.x + end.center.x - toolbar.width) / 2
    val minX = edgeMargin.coerceAtMost((area.width - toolbar.width) / 2).coerceAtLeast(0f)
    val maxX = (area.width - toolbar.width - edgeMargin).coerceAtLeast(minX)

    return ToolbarPlacement(Offset(x.coerceIn(minX, maxX), y.coerceIn(0f, maxY)), above = above >= 0f)
}
