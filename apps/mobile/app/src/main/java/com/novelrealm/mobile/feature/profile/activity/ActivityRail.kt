package com.novelrealm.mobile.feature.profile.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal val RailWidth = NrSocialGeometry.avatar
private val NodeSize = NrSocialGeometry.compactAvatar
private val LineWidth = NrLayout.focusStroke

/** Where the line of the timeline runs past a node: from above it, below it, or both. */
internal data class RailSpan(val above: Boolean, val below: Boolean)

/**
 * The column on the start side of the timeline: a line joining the publications, and on it the node of this one, a
 * tonal circle with the icon of its kind.
 */
@Composable
internal fun ActivityRail(icon: ImageVector, span: RailSpan, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val colors = MaterialTheme.colorScheme

    Box(modifier.width(RailWidth).fillMaxHeight().drawBehind {
        val x = size.width / 2
        val node = (NrSpace.xs + NodeSize / 2).toPx()
        val top = if (span.above) 0f else node
        val bottom = if (span.below) size.height else node

        if (bottom > top) drawLine(line, Offset(x, top), Offset(x, bottom), LineWidth.toPx())
    }) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = NrSpace.xs).size(NodeSize).clip(NrShape.circle)
            .background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
            NrIcon(NrIconSpec(icon, null), Modifier.size(NrSize.iconMeta), tint = colors.onSecondaryContainer)
        }
    }
}
