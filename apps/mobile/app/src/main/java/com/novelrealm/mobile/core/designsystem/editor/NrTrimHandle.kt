package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize

private val KNOB_RADIUS = NrSize.iconMeta / 2
private const val SHADOW_ALPHA = 0.22f
private const val SHADOW_SPREAD = 1.08f
private const val SHINE_ALPHA = 0.35f
private const val SHINE_SIZE = 0.38f
private const val SHINE_SHIFT = 0.28f

/**
 * A handle that trims a run of text: its caret from [top] to [bottom], in pixels of the canvas it is drawn on. The
 * knob of the [start] handle leans before the caret and the other after it, so that neither covers the next line.
 */
data class NrTrimHandle(val top: Offset, val bottom: Offset, val start: Boolean = false) {
    /** The centre of the knob, hanging under the caret on its own side. */
    fun knob(radius: Float): Offset = bottom + Offset(if (start) -radius else radius, radius * 2)
}

/** Draws a trim handle: a caret, then a round knob under it that grows by [growth] while a finger holds it. */
fun DrawScope.drawTrimHandle(handle: NrTrimHandle, color: Color, growth: Float = 1f) {
    val radius = KNOB_RADIUS.toPx()
    val knob = handle.knob(radius)

    drawLine(color, handle.top, handle.bottom, NrLayout.focusStroke.toPx(), StrokeCap.Round)
    scale(growth, pivot = handle.bottom) {
        drawCircle(Color.Black.copy(alpha = SHADOW_ALPHA), radius * SHADOW_SPREAD, knob + Offset(0f,
            NrLayout.hairline.toPx()))
        drawLine(color, handle.bottom, knob, strokeWidth = radius)
        drawCircle(color, radius, knob)
        drawCircle(Color.White.copy(alpha = SHINE_ALPHA), radius * SHINE_SIZE,
            knob - Offset(radius, radius) * SHINE_SHIFT)
    }
}
