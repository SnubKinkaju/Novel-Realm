package com.novelrealm.mobile.feature.reader.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.DpSize
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.platformMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

private const val DROP_COUNT = 9
private const val RAIN_DURATION_MILLIS = 1500

/** The share of a drop's fall spent fading in, and the point where it starts fading out before the bottom. */
private const val FADE_IN_END = 0.12f
private const val FADE_OUT_START = 0.72f
private const val FADE_OUT_LENGTH = 0.28f

/** A drop sits in the middle of its column, then shifts by a jitter derived from its index. */
private const val COLUMN_MIDDLE = 0.5f
private const val COLUMN_JITTER_FACTOR = 7
private const val COLUMN_JITTER_STEPS = 5
private const val COLUMN_JITTER_CENTER = 2
private const val COLUMN_JITTER_FRACTION = 0.018f
private const val DELAY_FACTOR = 13
private const val DELAY_STEPS = 7
private const val DELAY_FRACTION = 0.055f
private const val SIZE_FACTOR = 5
private val DropRoles = listOf(NrTextRole.Body, NrTextRole.Title, NrTextRole.Headline)

/** Drops start above the top edge, so that they enter the screen rather than appear on it. */
private val DropStartOffset = NrSize.iconState

private data class RainDrop(val xFraction: Float, val delay: Float, val sizeIndex: Int)

/**
 * A short rain of the emoji the reader just added, which acknowledges a reaction whose count is out of sight.
 *
 * The drops derive from their index rather than from a random draw, so that two reactions in a row give the same
 * rain. The rain has no pointer input: taps go through to the text of the chapter.
 */
@Composable
fun EmojiRainAnimation(emoji: String, onDone: () -> Unit, modifier: Modifier = Modifier,
    motion: NrMotion = platformMotion()) {
    val currentOnDone by rememberUpdatedState(onDone)

    if (motion != NrMotion.Full) {
        SideEffect(emoji) { currentOnDone() }

        return
    }

    val progress = remember(emoji) { Animatable(0f) }
    val drops = remember { List(DROP_COUNT, ::rainDrop) }

    LaunchedEffect(emoji) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = RAIN_DURATION_MILLIS, easing = LinearEasing))
        currentOnDone()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val area = DpSize(width = maxWidth, height = maxHeight)

        drops.forEach { drop -> FallingEmoji(emoji = emoji, drop = drop, rainProgress = progress.value, area = area) }
    }
}

@Composable
private fun FallingEmoji(emoji: String, drop: RainDrop, rainProgress: Float, area: DpSize) {
    val fall = dropProgress(rainProgress, drop.delay)

    if (fall <= 0f) return

    NrText(
        role = DropRoles[drop.sizeIndex],
        text = emoji,
        modifier = Modifier
            .offset(
                x = area.width * drop.xFraction - NrSpace.sm - NrSpace.hair * drop.sizeIndex,
                y = area.height * fall - DropStartOffset,
            )
            // An emoji is a colour glyph: the text colour has no effect on it, the alpha of the layer does.
            .alpha(dropAlpha(fall)).clearAndSetSemantics {},
    )
}

/** Spread over the width, each drop slightly shifted so that they do not line up like a comb. */
private fun rainDrop(index: Int): RainDrop = RainDrop(
    xFraction = (index + COLUMN_MIDDLE) / DROP_COUNT +
        ((index * COLUMN_JITTER_FACTOR % COLUMN_JITTER_STEPS) - COLUMN_JITTER_CENTER) * COLUMN_JITTER_FRACTION,
    delay = (index * DELAY_FACTOR % DELAY_STEPS) * DELAY_FRACTION,
    sizeIndex = index * SIZE_FACTOR % DropRoles.size,
)

/** Each drop falls over its own share of the rain: a late one falls faster, and every drop is gone at the end. */
private fun dropProgress(rainProgress: Float, delay: Float): Float =
    ((rainProgress - delay) / (1f - delay)).coerceIn(0f, 1f)

private fun dropAlpha(fall: Float): Float = when {
    fall < FADE_IN_END -> fall / FADE_IN_END
    fall > FADE_OUT_START -> (1f - fall) / FADE_OUT_LENGTH
    else -> 1f
}
