package com.novelrealm.mobile.feature.reader.quote.highlight

import androidx.compose.animation.core.FastOutSlowInEasing

internal const val GLIDE_MILLIS = 120

private const val NANOS_PER_MILLI = 1_000_000L
private const val GLIDE_NANOS = GLIDE_MILLIS * NANOS_PER_MILLI

internal class HighlightTween {
    private var from = emptyList<LineBox>()
    private var drawn = emptyList<LineBox>()
    private var startNanos = 0L

    var target = emptyList<LineBox>()
        private set

    fun retarget(boxes: List<LineBox>, nowNanos: Long, glide: Boolean) {
        from = if (glide && boxes.isNotEmpty()) drawn else emptyList()
        drawn = from
        target = boxes
        startNanos = nowNanos
    }

    fun gliding(nowNanos: Long): Boolean = from.isNotEmpty() && nowNanos - startNanos < GLIDE_NANOS

    fun boxesAt(nowNanos: Long): List<LineBox> {
        val fraction = ((nowNanos - startNanos).toFloat() / GLIDE_NANOS).coerceIn(0f, 1f)
        val eased = if (fraction == 0f || fraction == 1f) fraction else FastOutSlowInEasing.transform(fraction)
        drawn = tweenBoxes(from, target, eased)

        return drawn
    }
}
