package com.novelrealm.mobile.feature.reader.swipe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.novel.formatChapterNumber
import kotlin.math.abs

/** Below this share of the threshold the hint stays hidden, so that brushing the screen shows nothing. */
private const val HINT_VISIBLE_PROGRESS = 0.06f

private const val HINT_START_SCALE = 0.82f
private const val HINT_SCALE_GROWTH = 0.18f
private const val HINT_START_ALPHA = 0.35f
private const val HINT_ALPHA_GROWTH = 0.65f

private const val TOP_ANGLE = -90f
private const val FULL_TURN = 360f

private val RingStroke = NrLayout.focusStroke

private data class SwipeHintLook(
    val fill: Color,
    val content: Color,
    val track: Color,
    val accent: Color,
)

/**
 * A round badge circled by a ring that fills with the gesture. The ring closes exactly at the threshold, then the
 * badge fills at once: the reader knows before letting go whether the chapter will change. It grows and gains
 * opacity with the gesture, so that a light touch barely shows.
 */
@Composable
internal fun SwipeHintIndicator(
    offset: Float,
    thresholdPx: Float,
    swipe: ChapterSwipe,
    owner: NrAppearance = materialAppearance(),
) {
    val goingNext = offset < 0f
    val target = (if (goingNext) swipe.next else swipe.previous) ?: return
    val progress = (abs(offset) / thresholdPx).coerceIn(0f, 1f)

    if (progress < HINT_VISIBLE_PROGRESS) return

    val look = owner.swipeHintLook(armed = progress >= 1f, foreground = swipe.foreground)
    Box(
        contentAlignment = if (goingNext) Alignment.CenterEnd else Alignment.CenterStart,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = NrSpace.lg),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(NrSize.row)
                .scale(HINT_START_SCALE + HINT_SCALE_GROWTH * progress)
                .alpha(HINT_START_ALPHA + HINT_ALPHA_GROWTH * progress),
        ) {
            SwipeRing(progress = progress, goingNext = goingNext, look = look)
            SwipeHintLabel(chapterNumber = target.chapterNumber, goingNext = goingNext, color = look.content)
        }
    }
}

private fun NrAppearance.swipeHintLook(armed: Boolean, foreground: Color): SwipeHintLook {
    val colors = this.colors

    return SwipeHintLook(
        fill = if (armed) colors.accentFill else foreground.copy(alpha = 0.10f),
        content = if (armed) colors.onAccentFill else foreground.copy(alpha = 0.8f),
        track = foreground.copy(alpha = 0.14f),
        accent = colors.accentFill,
    )
}

/** The ring fills in the direction of the gesture: forwards for the next chapter, backwards for the previous one. */
@Composable
private fun SwipeRing(progress: Float, goingNext: Boolean, look: SwipeHintLook) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = RingStroke.toPx()
        drawCircle(color = look.fill, radius = size.minDimension / 2f - stroke)
        drawRing(color = look.track, sweepAngle = FULL_TURN, stroke = stroke)
        drawRing(
            color = look.accent,
            sweepAngle = if (goingNext) FULL_TURN * progress else -FULL_TURN * progress,
            stroke = stroke,
        )
    }
}

private fun DrawScope.drawRing(color: Color, sweepAngle: Float, stroke: Float) {
    val inset = stroke / 2f
    drawArc(
        color = color,
        startAngle = TOP_ANGLE,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
}

@Composable
private fun SwipeHintLabel(chapterNumber: Double, goingNext: Boolean, color: Color) {
    val arrow = if (goingNext) Icons.AutoMirrored.Filled.KeyboardArrowRight
        else Icons.AutoMirrored.Filled.KeyboardArrowLeft
    CompositionLocalProvider(LocalContentColor provides color) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            NrIcon(NrIconSpec(arrow, size = NrSize.iconInline))

            if (chapterNumber >= 0) NrText(NrTextRole.Meta, formatChapterNumber(chapterNumber))
        }
    }
}
