package com.novelrealm.mobile.core.designsystem.placeholder

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val DIMMED = 0.72f

/** One loading block the size of what it stands for, such as a card being drawn; it pulses like [NrSkeleton]. */
@Composable
fun NrSkeletonBlock(modifier: Modifier = Modifier, owner: NrAppearance = materialAppearance()) {
    val alpha = if (owner.motion == NrMotion.Full) {
        rememberInfiniteTransition(label = "loading block").animateFloat(
            initialValue = 1f, targetValue = DIMMED,
            animationSpec = infiniteRepeatable(tween(Duration.pulse), RepeatMode.Reverse), label = "loading pulse",
        ).value
    } else {
        1f
    }

    Box(modifier.clearAndSetSemantics { contentDescription = "Chargement" }.alpha(alpha)
        .background(MaterialTheme.colorScheme.surfaceVariant))
}
