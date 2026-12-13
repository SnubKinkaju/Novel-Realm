package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.motion.loopsAnimations
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlin.math.roundToInt

private const val ROW_COUNT = 5

private const val PARAGRAPH_COUNT = 3

private const val TITLE_WIDTH = 0.75f

private const val META_WIDTH = 0.48f

private const val DIMMED = 0.72f

@Composable
fun NrSkeleton(pattern: NrSkeletonPattern, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val loading = stringResource(R.string.kit_loading_state)

    val pulse = rememberSkeletonPulse(owner)
    val bone = Modifier.background(MaterialTheme.colorScheme.outlineVariant, NrShape.small)
    // The bones never overlap, so the pulse may fade each of them rather than a layer drawn off screen at every frame.
    // The clip keeps the bones that overflow a short region inside it, as Modifier.alpha did.
    val pulsing = Modifier.graphicsLayer {
        alpha = pulse.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
        clip = true
    }

    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

    // A Layout reads the width it is given while it measures, so the skeleton composes in one pass on the first frame
    // of a screen, where a BoxWithConstraints would compose it again inside its own measure.
    Layout({
        Column(verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
            when (pattern) {
                NrSkeletonPattern.MediaGrid -> repeat(2) { SkeletonCovers(coverColumns(window) + 1) }
                NrSkeletonPattern.Row -> repeat(ROW_COUNT) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NrLayout.rowGap)) {
                        Box(Modifier.size(NrSize.touch).then(bone))
                        SkeletonLines()
                    }
                }
                NrSkeletonPattern.Text -> repeat(PARAGRAPH_COUNT) { SkeletonLines() }
            }
        }
    }, modifier.clearAndSetSemantics { contentDescription = loading }.then(pulsing).fillMaxWidth(),
        GutterPolicy)
}

private val GutterPolicy = MeasurePolicy { measurables, constraints ->
    val gutter = NrLayout.pageGutter(constraints.maxWidth.toDp()).roundToPx()
    val bones = measurables.single().measure(constraints.offset(-2 * gutter, -2 * gutter).copyMaxDimensions())
    val width = constraints.constrainWidth(bones.width + 2 * gutter)

    layout(width, constraints.constrainHeight(bones.height + 2 * gutter)) { bones.place(gutter, gutter) }
}

private fun coverColumns(width: Dp): Int {
    val inner = width - NrLayout.pageGutter(width) * 2

    return ((inner + NrLayout.gridGap) / (NrSize.gridMin + NrLayout.gridGap)).toInt().coerceAtLeast(1)
}

/** A row of grid covers, as many of the [most] composed as fit: the window's count, and one more, bounds them. */
@Composable
private fun SkeletonCovers(most: Int) {
    val bone = Modifier.background(MaterialTheme.colorScheme.outlineVariant, NrShape.small)

    Layout({ repeat(most) { Box(bone) } }) { measurables, constraints ->
        val gap = NrLayout.gridGap.roundToPx()
        val columns = ((constraints.maxWidth + gap) / (NrSize.gridMin.roundToPx() + gap)).coerceIn(1, measurables.size)
        val cell = (constraints.maxWidth - gap * (columns - 1)) / columns
        val height = (cell / NrLayout.coverRatio).roundToInt()
        val covers = measurables.take(columns).map { it.measure(Constraints.fixed(cell, height)) }

        layout(constraints.maxWidth, height) {
            covers.forEachIndexed { index, cover -> cover.place(index * (cell + gap), 0) }
        }
    }
}

@Composable
private fun SkeletonLines() {
    val bone = Modifier.background(MaterialTheme.colorScheme.outlineVariant, NrShape.small)

    Column(verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Box(Modifier.fillMaxWidth(TITLE_WIDTH).height(NrSpace.lg).then(bone))
        Box(Modifier.fillMaxWidth(META_WIDTH).height(NrSpace.md).then(bone))
    }
}

/** The pulse of the loading placeholders, read when they draw, so that a step of it neither composes nor lays out. */
@Composable
internal fun rememberSkeletonPulse(owner: NrAppearance): State<Float> = if (loopsAnimations(owner)) {
    rememberInfiniteTransition(label = "loading pulse").animateFloat(
        initialValue = 1f, targetValue = DIMMED,
        animationSpec = infiniteRepeatable(tween(Duration.pulse), RepeatMode.Reverse), label = "loading pulse",
    )
} else {
    rememberUpdatedState(1f)
}
