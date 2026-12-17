// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.tabs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.offset
import com.novelrealm.mobile.core.designsystem.badge.Pill
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialDark
import com.novelrealm.mobile.core.designsystem.theme.tabBadge

@Composable
@NonRestartableComposable
fun TabText(text: String, modifier: Modifier = Modifier) = TabText(text, null, modifier)

@Composable
fun TabText(text: String, badgeCount: Int?, modifier: Modifier = Modifier) {
    val pillAlpha = if (materialDark()) Opacity.pressed else Opacity.hover

    Layout(
        modifier = modifier,
        content = {
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (badgeCount != null) {
                Pill(
                    text = "$badgeCount",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                    style = MaterialTheme.typography.tabBadge,
                )
            }
        },
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val badge = measurables.getOrNull(1)?.measure(looseConstraints)
        val badgeWidth = badge?.width ?: 0
        // Scrollable tabs have unbounded width, so weight cannot reserve space for the badge.
        val label = measurables[0].measure(looseConstraints.offset(horizontal = -badgeWidth))
        val height = maxOf(label.height, badge?.height ?: 0)
        layout(label.width + badgeWidth, height) {
            label.placeRelative(0, (height - label.height) / 2)
            badge?.placeRelative(label.width, (height - badge.height) / 2)
        }
    }
}
