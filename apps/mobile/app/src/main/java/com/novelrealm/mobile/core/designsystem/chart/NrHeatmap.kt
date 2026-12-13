package com.novelrealm.mobile.core.designsystem.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

private const val WEEK = 7
private const val GAP = 0.18f
private val LegendCell = 10.dp

/** The shades of a cell, from an empty day to the busiest ones. */
private val Levels = listOf(0f, 0.3f, 0.55f, 0.8f, 1f)

/**
 * Days in columns of weeks, Monday on top, each cell shaded by its value against the busiest day. [leadingBlank] is the
 * number of empty cells before the first day, so that it lands on its weekday.
 */
data class NrHeatmapData(val values: List<Long>, val leadingBlank: Int)

/** A calendar of activity with a legend showing the scale from least to most active. */
@Composable
fun NrHeatmap(data: NrHeatmapData, summary: String, modifier: Modifier = Modifier) {
    val cells = List(data.leadingBlank) { null } + data.values
    val weeks = (cells.size + WEEK - 1) / WEEK
    val highest = data.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val color = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(weeks.toFloat() / WEEK)) {
            val step = size.width / weeks
            val side = step * (1 - GAP)
            val radius = CornerRadius(side / 4)

            cells.forEachIndexed { index, value ->
                if (value != null) {
                    val origin = Offset(step * (index / WEEK), step * (index % WEEK))
                    drawRoundRect(shade(value, highest, color, empty), origin, Size(side, side), radius)
                }
            }
        }

        Legend(color, empty)
    }
}

@Composable
private fun Legend(color: Color, empty: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs, Alignment.End),
        verticalAlignment = Alignment.CenterVertically) {
        NrText(NrTextRole.Meta, stringResource(R.string.kit_heatmap_less_label))
        Levels.forEach { level ->
            Canvas(Modifier.size(LegendCell)) {
                drawRoundRect(if (level == 0f) empty else color.copy(alpha = level),
                    cornerRadius = CornerRadius(2.dp.toPx()))
            }
        }

        NrText(NrTextRole.Meta, stringResource(R.string.kit_heatmap_more_label))
    }
}

private fun shade(value: Long, highest: Long, color: Color, empty: Color): Color {
    if (value <= 0) return empty

    val level = ((value.toFloat() / highest) * (Levels.size - 1)).toInt().coerceIn(1, Levels.size - 1)

    return color.copy(alpha = Levels[level])
}
