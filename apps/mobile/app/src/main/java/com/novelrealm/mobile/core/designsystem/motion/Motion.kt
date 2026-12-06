package com.novelrealm.mobile.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private const val POP_FROM_SCALE = 0.7f

@Composable
fun rememberReducedMotion(owner: NrAppearance = materialAppearance()): Boolean = owner.motion != NrMotion.Full

fun <T> responsiveSpring(reducedMotion: Boolean): AnimationSpec<T> =
    (if (reducedMotion) NrMotion.Instant else NrMotion.Full).controlSpring()

typealias DiscussionHaptics = NrHaptics

@Composable
fun rememberDiscussionHaptics(): DiscussionHaptics = rememberNrHaptics()

@Composable
fun rememberPopScale(lit: Boolean, owner: NrAppearance = materialAppearance()): Float {
    val motion = owner.motion
    val scale = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(lit) }

    LaunchedEffect(lit, motion) {
        val activated = lit && !previous
        previous = lit

        if (activated && motion == NrMotion.Full) {
            scale.snapTo(POP_FROM_SCALE)
            scale.animateTo(1f, motion.selectionSpring())
        } else {
            scale.snapTo(1f)
        }
    }

    return scale.value
}

@Composable
fun rememberEntrance(arriving: Boolean, owner: NrAppearance = materialAppearance()): Animatable<Float, *> {
    val motion = owner.motion
    val entrance = remember { Animatable(if (arriving && motion == NrMotion.Full) 0f else 1f) }

    LaunchedEffect(motion) { entrance.animateTo(1f, motion.controlSpring()) }

    return entrance
}
