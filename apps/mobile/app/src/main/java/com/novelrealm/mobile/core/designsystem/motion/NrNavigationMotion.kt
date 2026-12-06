// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Curve
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

private const val AXIS_DISTANCE_DIVISOR = 12

/** The share of a fade through that the outgoing screen takes, before the incoming one starts to appear. */
private const val FADE_THROUGH_OUTGOING = 0.35f

private const val FADE_THROUGH_OUT = (Duration.fadeThrough * FADE_THROUGH_OUTGOING).toInt()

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

/** Mihon's switch of tab, a fade through: the tab left fades out quickly, then the chosen one fades in, in place. */
fun NrMotion.tabEnter(): EnterTransition = when (this) {
    NrMotion.Instant -> EnterTransition.None
    NrMotion.Reduced -> fadeIn(effect())
    NrMotion.Full -> fadeIn(tween(Duration.fadeThrough - FADE_THROUGH_OUT, FADE_THROUGH_OUT, Curve.decelerate))
}

fun NrMotion.tabExit(): ExitTransition = when (this) {
    NrMotion.Instant -> ExitTransition.None
    NrMotion.Reduced -> fadeOut(effect())
    NrMotion.Full -> fadeOut(tween(FADE_THROUGH_OUT, easing = Curve.accelerate))
}
