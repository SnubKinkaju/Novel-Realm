package com.novelrealm.mobile.feature.reader.style

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal data class ReaderTrackSpec(
    val label: String,
    val valueLabel: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
    val steps: Int = 0,
    val enabled: Boolean = true,
)

/** The native slider handles keyboard steps, RTL dragging and the accessibility set-progress action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderTrack(
    spec: ReaderTrackSpec,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (spec.enabled) colors.primary else colors.outline
    val fraction = ((spec.value - spec.range.start) / (spec.range.endInclusive - spec.range.start)).coerceIn(0f, 1f)

    Slider(
        value = spec.value, onValueChange = onChange, valueRange = spec.range,
        steps = spec.steps, enabled = spec.enabled,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = spec.label
            stateDescription = spec.valueLabel
        }.fillMaxWidth().height(NrSize.touch),
        thumb = { Box(Modifier.size(NrSpace.lg).background(accent, NrShape.circle)) },
        track = {
            Box(Modifier.fillMaxWidth().height(NrSpace.xs).clip(NrShape.pill).background(colors.outlineVariant)) {
                Box(Modifier.fillMaxWidth(fraction).height(NrSpace.xs).background(accent))
            }
        },
    )
}
