package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import com.novelrealm.mobile.core.designsystem.motion.loopsAnimations
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val ARC_START = -90f

private const val ARC_SWEEP = 260f
private const val RING_TRACK_ALPHA = 0.25f

@Composable
fun NrProgress(modifier: Modifier = Modifier, decorative: Boolean = false, owner: NrAppearance = materialAppearance()) {
    val ink = LocalContentColor.current
    val target = modifier.size(NrSize.iconState)
    val semantics = if (decorative) Modifier.clearAndSetSemantics {} else Modifier.progressSemantics()

    if (loopsAnimations(owner)) {
        CircularProgressIndicator(modifier = target.then(semantics), color = ink, strokeWidth = NrLayout.focusStroke)
    } else {
        Canvas(target.then(semantics)) {
            val stroke = NrLayout.focusStroke.toPx()
            val inset = stroke / 2f
            drawArc(ink, ARC_START, ARC_SWEEP, false, Offset(inset, inset), Size(size.width - stroke,
                size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** A bar with a known fraction, or indeterminate progress when no estimate is available. */
@Composable
fun NrProgress(progress: (() -> Float)?, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    if (progress != null) {
        LinearProgressIndicator(progress = { progress().coerceIn(0f, 1f) }, modifier = modifier)
    } else if (loopsAnimations(owner)) {
        LinearProgressIndicator(modifier = modifier)
    } else {
        LinearProgressIndicator(progress = { 0.5f },
            modifier = modifier.clearAndSetSemantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            })
    }
}

@Composable
fun NrProgressRing(progress: Float?, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val owner = materialAppearance()

    if (progress == null) {
        CompositionLocalProvider(LocalContentColor provides color) { NrProgress(modifier, owner = owner) }
    } else {
        val fraction by animateFloatAsState(progress.coerceIn(0f, 1f), owner.motion.effect(), label = "progress ring")

        CircularProgressIndicator(progress = { fraction }, modifier = modifier.size(NrSize.iconState),
            color = color, strokeWidth = NrLayout.focusStroke, trackColor = color.copy(alpha = RING_TRACK_ALPHA),
            strokeCap = StrokeCap.Round)
    }
}
