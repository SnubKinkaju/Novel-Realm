// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.spacing

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

@Composable
internal fun WrappingRow(horizontalSpacing: Dp, modifier: Modifier = Modifier, verticalSpacing: Dp = NrSpace.none,
    content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { children, bounds ->
        val gap = horizontalSpacing.roundToPx()
        val lineGap = verticalSpacing.roundToPx()
        val chips = children.map { it.measure(bounds.copy(minWidth = 0, minHeight = 0)) }
        var x = 0
        var y = 0
        var lineHeight = 0
        val positions = chips.map { chip ->
            if (x > 0 && x + chip.width > bounds.maxWidth) {
                y += lineHeight + lineGap
                x = 0
                lineHeight = 0
            }

            val position = IntOffset(x, y)
            x += chip.width + gap
            lineHeight = maxOf(lineHeight, chip.height)
            position
        }

        layout(bounds.maxWidth, (y + lineHeight).coerceIn(bounds.minHeight, bounds.maxHeight)) {
            chips.forEachIndexed { index, chip -> chip.placeRelative(positions[index]) }
        }
    }
}
