// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.preferencescreen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

private const val HIGHLIGHT_MILLIS = 3_000L
private const val HIGHLIGHT_ALPHA = 0.12f
private const val BLINKS = 5
private const val BLINK_MILLIS = 200
private const val BLINK_DELAY_MILLIS = 600

/**
 * Mihon's blink on the setting a search led to. Only the first composition counts: the screen forgets the target once
 * it scrolled to it, and the row keeps blinking.
 */
@Composable
fun PreferenceHighlight(highlighted: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val target = remember { highlighted }
    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target) {
            blinking = true
            delay(HIGHLIGHT_MILLIS)
            blinking = false
        }
    }

    val tint = MaterialTheme.colorScheme.surfaceTint.copy(alpha = HIGHLIGHT_ALPHA)
    val color by animateColorAsState(if (blinking) tint else Color.Transparent, animationSpec = if (blinking) {
        repeatable(BLINKS, tween(BLINK_MILLIS), RepeatMode.Reverse, StartOffset(BLINK_DELAY_MILLIS,
            StartOffsetType.Delay))
    } else tween(BLINK_MILLIS), label = "highlight")

    Box(modifier.background(color)) { content() }
}
