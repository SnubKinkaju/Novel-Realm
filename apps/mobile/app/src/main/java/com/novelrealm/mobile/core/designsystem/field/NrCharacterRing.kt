package com.novelrealm.mobile.core.designsystem.field

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** The count left shows from this many characters before the limit. */
private const val NEAR = 20
private const val START_ANGLE = -90f
private const val FULL_TURN = 360f

/** [used] characters of [limit]; [strained] warns before the limit, when the words no longer fit their room. */
data class NrBudgetSpec(val used: Int, val limit: Int, val strained: Boolean = false)

/**
 * The character budget as X draws it beside its composer: a ring that fills as the text grows, the count left once
 * the end is near, the warning colour when near or strained, the danger colour at the limit.
 */
@Composable
fun NrCharacterRing(spec: NrBudgetSpec, modifier: Modifier = Modifier) {
    val appearance = materialAppearance()
    val colors = appearance.colors
    val left = spec.limit - spec.used
    val near = left <= NEAR
    val target = when {
        left <= 0 -> colors.dangerInk
        near || spec.strained -> colors.warningInk
        else -> colors.accentInk
    }

    val ink by animateColorAsState(target, appearance.motion.effect(), label = "budget colour")
    val share by animateFloatAsState((spec.used.toFloat() / spec.limit).coerceIn(0f, 1f),
        appearance.motion.effect(), label = "budget")
    val track = colors.outline

    val remaining = pluralStringResource(R.plurals.kit_character_remaining_count, left, left)

    Row(modifier.semantics(mergeDescendants = true) { contentDescription = remaining },
        Arrangement.spacedBy(NrSpace.xs), Alignment.CenterVertically) {
        if (near) {
            CompositionLocalProvider(LocalContentColor provides ink) { NrText(NrTextRole.Meta, "$left") }
        }

        Canvas(Modifier.size(NrSize.iconAction)) {
            val stroke = NrLayout.focusStroke.toPx()
            val inset = Offset(stroke / 2, stroke / 2)
            val ring = Size(size.width - stroke, size.height - stroke)

            drawArc(track, 0f, FULL_TURN, false, inset, ring, style = Stroke(stroke))
            drawArc(ink, START_ANGLE, FULL_TURN * share, false, inset, ring,
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
