package com.novelrealm.mobile.core.designsystem.typing

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val DIM = 0.3f
private const val STILL = 0.6f
private const val DOTS = 3

/** Three dots that pulse one after the other while someone types; still when motion is reduced. */
@Composable
fun NrTypingDots(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val animated = materialAppearance().motion == NrMotion.Full
    val transition = rememberInfiniteTransition(label = "typing")

    Row(modifier.clearAndSetSemantics {}, Arrangement.spacedBy(NrSpace.xs), Alignment.CenterVertically) {
        repeat(DOTS) { index ->
            val pulse by transition.animateFloat(DIM, 1f, infiniteRepeatable(tween(Duration.pulse / 2),
                RepeatMode.Reverse, StartOffset(index * Duration.fast)), label = "dot")

            Box(Modifier.size(NrSpace.xs + NrSpace.hair).graphicsLayer { alpha = if (animated) pulse else STILL }
                .background(color, NrShape.circle))
        }
    }
}
