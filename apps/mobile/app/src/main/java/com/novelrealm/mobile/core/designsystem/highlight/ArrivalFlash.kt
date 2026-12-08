package com.novelrealm.mobile.core.designsystem.highlight

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlinx.coroutines.delay

private const val FADE_MILLIS = 1_800

/** Wait for the unfolded list to lay out the target before requesting focus. */
private const val SCROLL_DELAY_MILLIS = 320L

/** Focus brings the item into view in both lazy lists and scrolling columns without needing the parent scroll state. */
@Stable
class ArrivalFlash internal constructor(val modifier: Modifier, private val flash: Animatable<Float, *>) {
    val level: Float
        get() = flash.value
}

@Composable
fun rememberArrivalFlash(onFinish: (() -> Unit)?): ArrivalFlash =
    materialAppearance().rememberArrivalFlash(onFinish)

@Composable
fun NrAppearance.rememberArrivalFlash(onFinish: (() -> Unit)?): ArrivalFlash {
    val focusRequester = remember { FocusRequester() }
    val flash = remember { Animatable(0f) }
    val currentOnFinish by rememberUpdatedState(onFinish)
    val arriving = onFinish != null

    val motion = this.motion

    LaunchedEffect(arriving, motion) {
        if (arriving) {
            if (motion == NrMotion.Full) {
                flash.snapTo(1f)
                delay(SCROLL_DELAY_MILLIS)
            }

            runCatching { focusRequester.requestFocus() }
            flash.animateTo(0f, motion.effect(FADE_MILLIS))
            currentOnFinish?.invoke()
        }
    }

    val modifier = if (arriving) Modifier.focusRequester(focusRequester).focusable() else Modifier

    return remember(arriving) { ArrivalFlash(modifier, flash) }
}
