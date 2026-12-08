package com.novelrealm.mobile.core.designsystem.avatar

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.zIndex
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout

/**
 * A row of overlapping items, the first on top, such as the faces before « Suivi par … » or the covers of the novels
 * two readers share. It is decorative: the text beside it carries the meaning.
 */
@Composable
fun NrOverlapStack(spec: NrOverlapSpec, modifier: Modifier = Modifier, item: @Composable (index: Int) -> Unit) {
    val ring = if (spec.ringColor.isSpecified) spec.ringColor else MaterialTheme.colorScheme.background
    val step = spec.itemSize.width - spec.overlap
    val width = spec.itemSize.width * spec.count - spec.overlap * (spec.count - 1).coerceAtLeast(0)

    Box(modifier.size(width.coerceAtLeast(spec.itemSize.width), spec.itemSize.height).clearAndSetSemantics {}) {
        repeat(spec.count) { index ->
            Box(Modifier.offset(x = step * index).zIndex((spec.count - index).toFloat()).size(spec.itemSize)
                .clip(spec.shape).border(spec.ring, ring, spec.shape)) {
                item(index)
            }
        }
    }
}

/** [ring] is drawn in [ringColor], the page's background by default, so overlapping items stay apart. */
data class NrOverlapSpec(val count: Int, val itemSize: DpSize, val overlap: Dp, val shape: Shape,
    val ring: Dp = NrLayout.hairline, val ringColor: Color = Color.Unspecified)
