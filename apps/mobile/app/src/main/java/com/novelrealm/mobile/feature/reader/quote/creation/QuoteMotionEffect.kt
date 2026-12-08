package com.novelrealm.mobile.feature.reader.quote.creation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.feature.reader.quote.highlight.GLIDE_MILLIS
import com.novelrealm.mobile.feature.reader.quote.motion.MotionLevel
import com.novelrealm.mobile.feature.reader.quote.motion.QuoteMotion
import com.novelrealm.mobile.feature.reader.quote.motion.RESTING_GLOW
import com.novelrealm.mobile.feature.reader.quote.motion.quoteMotionLevel
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PRESENCE_MILLIS = 160
private const val SURGE_MILLIS = 280
private const val SETTLE_MILLIS = 900
private const val RISE_MILLIS = 620
private const val BLOOM_MILLIS = 700
private const val HANDLES_DELAY_MILLIS = 70L
private const val EXIT_MILLIS = 200
private const val SAVED_FLASH_MILLIS = 150
private const val SAVED_FADE_MILLIS = 420
private const val SAVED_GLOW = 0.8f

/** Keep drawing past the glide duration so its final frame lands on the exact selection bounds. */
private const val GLIDE_TAIL_MILLIS = 48

private const val NANOS_PER_MILLI = 1_000_000L

@Composable
internal fun QuoteMotionEffect(quote: QuoteSelectionState, policy: NrMotion) {
    val level = policy.quoteMotionLevel()
    val motion = quote.motion

    SideEffect { motion.level = level }

    LaunchedEffect(quote, level) {
        var previous: QuoteRange? = null
        var glide: Job? = null
        var exit: Job? = null

        snapshotFlow { quote.range }.collect { range ->
            when {
                range != null && previous == null -> {
                    exit?.cancel()
                    quote.shown = range
                    enter(motion, level)
                }

                range != null -> {
                    quote.shown = range
                    glide?.cancel()

                    if (level.decorated) glide = launch { tickGlide(motion) }
                }

                previous != null -> exit = launch {
                    leave(motion, saved = quote.uiState.confirmation != null && motion.launch != null)
                    quote.shown = null
                }
            }

            previous = range
        }
    }
}

private fun CoroutineScope.enter(motion: QuoteMotion, level: MotionLevel) {
    if (!level.decorated) {
        launch { settleAtOnce(motion) }

        return
    }

    launch { motion.presence.animateTo(1f, tween(PRESENCE_MILLIS)) }
    launch {
        motion.reveal.snapTo(0f)
        motion.reveal.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f))
    }

    launch {
        motion.handles.snapTo(0f)
        delay(HANDLES_DELAY_MILLIS)
        motion.handles.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 520f))
    }

    surge(motion)
}

private fun CoroutineScope.surge(motion: QuoteMotion) {
    launch {
        motion.rise.snapTo(0f)
        motion.rise.animateTo(1f, tween(RISE_MILLIS, easing = FastOutSlowInEasing))
    }

    launch {
        motion.bloom.snapTo(0f)
        motion.bloom.animateTo(1f, tween(BLOOM_MILLIS, easing = LinearOutSlowInEasing))
    }

    launch {
        motion.glow.animateTo(1f, tween(SURGE_MILLIS, easing = FastOutSlowInEasing))
        motion.glow.animateTo(RESTING_GLOW, tween(SETTLE_MILLIS, easing = LinearOutSlowInEasing))
    }
}

private suspend fun settleAtOnce(motion: QuoteMotion) {
    motion.presence.snapTo(1f)
    motion.reveal.snapTo(1f)
    motion.handles.snapTo(1f)
    motion.rise.snapTo(1f)
    motion.bloom.snapTo(1f)
    motion.glow.snapTo(RESTING_GLOW)
}

private suspend fun tickGlide(motion: QuoteMotion) {
    val start = withFrameNanos { it }
    val end = start + (GLIDE_MILLIS + GLIDE_TAIL_MILLIS) * NANOS_PER_MILLI
    var now = start

    while (now < end) {
        now = withFrameNanos { it }
        motion.advanceGlide(now)
    }
}

private suspend fun leave(motion: QuoteMotion, saved: Boolean) {
    if (!motion.level.animated) {
        listOf(motion.presence, motion.handles, motion.glow, motion.pulse).forEach { it.snapTo(0f) }

        return
    }

    coroutineScope {
        launch { motion.handles.animateTo(0f, tween(EXIT_MILLIS / 2)) }

        if (saved) {
            launch { flash(motion) }
            launch {
                motion.glow.animateTo(SAVED_GLOW, tween(SAVED_FLASH_MILLIS))
                motion.glow.animateTo(0f, tween(SAVED_FADE_MILLIS + SAVED_FLASH_MILLIS))
            }
        } else {
            launch { motion.presence.animateTo(0f, tween(EXIT_MILLIS)) }
            launch { motion.glow.animateTo(0f, tween(EXIT_MILLIS + EXIT_MILLIS / 2)) }
        }
    }
}

private suspend fun flash(motion: QuoteMotion) {
    motion.pulse.animateTo(1f, tween(SAVED_FLASH_MILLIS, easing = FastOutSlowInEasing))
    coroutineScope {
        launch { motion.pulse.animateTo(0f, tween(SAVED_FADE_MILLIS)) }
        launch { motion.presence.animateTo(0f, tween(SAVED_FADE_MILLIS, easing = LinearOutSlowInEasing)) }
    }
}
