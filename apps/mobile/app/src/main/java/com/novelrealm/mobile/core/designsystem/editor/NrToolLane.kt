package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/**
 * The row under an editor's canvas: a box of fixed height whose content, chosen by [key], cross-fades with a small
 * rise when the key changes. It never grows.
 */
@Composable
fun <T> NrToolLane(key: T, modifier: Modifier = Modifier, content: @Composable BoxScope.(T) -> Unit) {
    val motion = materialAppearance().motion
    val rise = with(LocalDensity.current) { NrSpace.sm.roundToPx() }

    AnimatedContent(key, modifier, transitionSpec = {
        val enter = fadeIn(motion.effect()) + if (motion == NrMotion.Full) {
            slideInVertically(motion.effect<IntOffset>()) { rise }
        } else {
            fadeIn(motion.effect())
        }

        enter togetherWith fadeOut(motion.effect())
    }, contentAlignment = Alignment.Center, label = "tool lane") { shown ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content(shown) }
    }
}
