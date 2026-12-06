package com.novelrealm.mobile.core.designsystem.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

private const val AXIS_DISTANCE_DIVISOR = 12

fun NrMotion.enter(direction: Int): EnterTransition = when (this) {
    NrMotion.Instant -> EnterTransition.None
    NrMotion.Reduced -> fadeIn(effect())
    NrMotion.Full -> fadeIn(effect(Duration.enter)) + slideInHorizontally(effect(Duration.enter)) {
        direction * it / AXIS_DISTANCE_DIVISOR
    }
}

fun NrMotion.exit(direction: Int): ExitTransition = when (this) {
    NrMotion.Instant -> ExitTransition.None
    NrMotion.Reduced -> fadeOut(effect())
    NrMotion.Full -> fadeOut(effect(Duration.exit)) + slideOutHorizontally(effect(Duration.exit)) {
        -direction * it / AXIS_DISTANCE_DIVISOR
    }
}
