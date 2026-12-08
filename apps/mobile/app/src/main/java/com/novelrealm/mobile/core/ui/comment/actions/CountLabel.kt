package com.novelrealm.mobile.core.ui.comment.actions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

private const val THOUSAND = 1_000L
private const val MILLION = 1_000_000L
private const val TENTHS = 10L
private const val DECIMAL_BELOW_TENTHS = 100L

/** The narrow no-break space French puts between a number and its unit. */
private const val UNIT_SPACE = ' '

/** A count as the action row prints it: 999, then 1,2 k, 12 k, 1,2 M, truncated as the large social apps do. */
internal fun compactCount(count: Long): String = when {
    count < THOUSAND -> count.toString()
    count < MILLION -> scaled(count, THOUSAND, "k")
    else -> scaled(count, MILLION, "M")
}

private fun scaled(count: Long, unit: Long, suffix: String): String {
    val tenths = count * TENTHS / unit
    val decimal = tenths % TENTHS
    val whole = tenths / TENTHS
    val number = if (tenths < DECIMAL_BELOW_TENTHS && decimal != 0L) "$whole,$decimal" else "$whole"

    return "$number$UNIT_SPACE$suffix"
}

/**
 * The count beside an action, hidden at 0. Its digits roll up when it grows and down when it shrinks, so a vote reads
 * as a change rather than a jump; the tabular figures keep the width still while they roll.
 */
@Composable
internal fun NrAppearance.RollingCount(count: Long, color: Color, active: Boolean) {
    val reducedMotion = rememberReducedMotion(owner = this)

    AnimatedContent(
        targetState = count,
        transitionSpec = { countTransition(initialState, targetState, reducedMotion) },
        label = "rollingCount",
    ) { shown ->
        if (shown > 0) {
            Text(
                text = compactCount(shown),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = color,
                modifier = Modifier.padding(start = NrSpace.xs),
            )
        }
    }
}

private fun countTransition(from: Long, to: Long, reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)

    val direction = if (to > from) 1 else -1
    val enter = slideInVertically(tween(Duration.normal)) { height -> height * direction } +
        fadeIn(tween(Duration.normal))
    val exit = slideOutVertically(tween(Duration.normal)) { height -> -height * direction } +
        fadeOut(tween(Duration.fast))

    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = true))
}
