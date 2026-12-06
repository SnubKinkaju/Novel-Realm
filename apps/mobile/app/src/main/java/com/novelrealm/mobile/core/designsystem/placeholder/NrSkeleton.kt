package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val ROW_COUNT = 5

private const val PARAGRAPH_COUNT = 3

private const val TITLE_WIDTH = 0.75f

private const val META_WIDTH = 0.48f

@Composable
fun NrSkeleton(pattern: NrSkeletonPattern, modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val alpha = if (owner.motion == NrMotion.Full) {
        rememberInfiniteTransition(label = "loading region").animateFloat(
            initialValue = 1f, targetValue = 0.72f,
            animationSpec = infiniteRepeatable(tween(Duration.pulse), RepeatMode.Reverse), label = "loading pulse",
        ).value
    } else {
        1f
    }

    val bone = Modifier.background(MaterialTheme.colorScheme.outlineVariant, NrShape.small)

    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription =
        "Chargement" }.alpha(alpha).fillMaxWidth()) {
        val gutter = NrLayout.pageGutter(maxWidth)
        val columns =
            ((maxWidth - gutter * 2 + NrLayout.gridGap) / (NrSize.gridMin + NrLayout.gridGap)).toInt().coerceAtLeast(1)
        Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
            when (pattern) {
                NrSkeletonPattern.MediaGrid -> repeat(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(NrLayout.gridGap)) {
                        repeat(columns) { Box(Modifier.weight(1f).aspectRatio(NrLayout.coverRatio).then(bone)) }
                    }
                }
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
