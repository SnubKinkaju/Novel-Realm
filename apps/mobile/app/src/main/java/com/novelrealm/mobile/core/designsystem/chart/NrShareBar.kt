package com.novelrealm.mobile.core.designsystem.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import java.text.NumberFormat

private val BarHeight = 12.dp
private val Dot = 10.dp
private const val FADED = 0.55f

/** One part of a whole, such as the chapters read in one genre. */
data class NrShare(val label: String, val value: Long)

/** The parts of a whole as one rounded bar cut in colours, and under it a legend with the share of each part. */
@Composable
fun NrShareBar(parts: List<NrShare>, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.value }.coerceAtLeast(1)
    val formatter = NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
    val colors = shareColors(parts.size)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        Canvas(Modifier.fillMaxWidth().height(BarHeight).clip(NrShape.pill)) {
            var start = 0f

            parts.forEachIndexed { index, part ->
                val width = size.width * part.value / total
                drawRect(colors[index], Offset(start, 0f), Size(width, size.height))
                start += width
            }
        }

        parts.forEachIndexed { index, part ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(NrSpace.sm),
                Alignment.CenterVertically) {
                Canvas(Modifier.size(Dot).clip(NrShape.circle)) { drawRect(colors[index]) }
                Text(part.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                NrText(NrTextRole.Meta, formatter.format(part.value.toDouble() / total))
            }
        }
    }
}

@Composable
private fun shareColors(count: Int): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val base = listOf(scheme.primary, scheme.tertiary, scheme.secondary)

    return List(count) { index -> base[index % base.size].copy(alpha = if (index < base.size) 1f else FADED) }
}
