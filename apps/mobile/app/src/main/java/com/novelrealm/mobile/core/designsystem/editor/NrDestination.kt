package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress

private val CIRCLE = NrSize.touch - NrSpace.sm
private val COMPACT_CIRCLE = NrSize.iconState

/** A destination of a share row: a circle with its icon over a short label, the whole of it one target. */
@Composable
fun NrDestination(spec: NrDestinationSpec, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(min = NrSize.touch).clip(NrShape.small)
        .clickable(spec.enabled && !spec.busy, role = Role.Button, onClick = onClick)
        .alpha(if (spec.enabled) 1f else Opacity.disabledInk),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (spec.compact) NrSpace.hair else NrSpace.xs)) {
        DestinationCircle(spec)
        NrText(NrTextRole.Meta, spec.label)
    }
}

/** The circle of a destination, holding its progress while it is busy, else its picture or its icon. */
@Composable
private fun DestinationCircle(spec: NrDestinationSpec) {
    val colors = materialAppearance().colors
    val circle = if (spec.compact) COMPACT_CIRCLE else CIRCLE
    val icon = if (spec.compact) NrSize.iconCompact else NrSize.iconAction
    val ink = if (spec.accent) colors.onAccentFill else colors.ink

    Box(Modifier.size(circle).clip(NrShape.circle)
        .background(if (spec.accent) colors.accentFill else colors.surfaceRaised),
        contentAlignment = Alignment.Center) {
        when {
            spec.busy -> NrProgress(Modifier.size(NrSize.iconInline), decorative = true)
            spec.picture != null -> Image(spec.picture, null, Modifier.size(icon))
            spec.icon != null -> Icon(spec.icon, null, Modifier.size(icon), tint = ink)
        }
    }
}

/**
 * Where a design can go: a label, an icon or an app's own [picture], and whether it is ready or under way. A [compact]
 * destination fits a top bar; an [accent] one is the main action of its row.
 */
data class NrDestinationSpec(
    val label: String,
    val icon: ImageVector? = null,
    val picture: ImageBitmap? = null,
    val enabled: Boolean = true,
    val busy: Boolean = false,
    val compact: Boolean = false,
    val accent: Boolean = false,
)
