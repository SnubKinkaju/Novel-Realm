package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private val PILL_WIDTH = NrSize.field
private val PILL_HEIGHT = NrSpace.section

/**
 * The tools of an editor in one row of icons without labels. The open tool sits in a pill that slides from one icon
 * to the next; [selected] is null when no tool is open.
 */
@Composable
fun NrToolDock(items: List<NrToolItem>, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val appearance = materialAppearance()
    val colors = appearance.colors

    BoxWithConstraints(modifier) {
        val slot = maxWidth / items.size
        val pillX = animateDpAsState(slot * (selected ?: 0) + (slot - PILL_WIDTH) / 2,
            appearance.motion.controlSpring(), label = "dock pill")
        val pillAlpha = animateFloatAsState(if (selected == null) 0f else 1f, appearance.motion.effect(),
            label = "dock pill alpha")

        Box(Modifier.align(Alignment.CenterStart).offset { IntOffset(pillX.value.roundToPx(), 0) }
            .graphicsLayer { alpha = pillAlpha.value }
            .size(PILL_WIDTH, PILL_HEIGHT).background(colors.surfaceRaised, NrShape.pill))
        Row(Modifier.fillMaxSize().selectableGroup()) {
            items.forEachIndexed { index, item ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(NrSize.touch).clip(NrShape.circle)
                        .selectable(index == selected, role = Role.Tab) { onSelect(index) }
                        .semantics { contentDescription = item.description },
                        contentAlignment = Alignment.Center) {
                        Icon(item.icon, null, Modifier.size(NrSize.iconAction),
                            tint = if (index == selected) colors.ink else colors.inkMuted)
                    }
                }
            }
        }
    }
}

/** A tool of a [NrToolDock]: an icon and what it says to a screen reader. */
data class NrToolItem(val description: String, val icon: ImageVector)
