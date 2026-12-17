package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private val SWATCH = NrSize.touch - NrSpace.lg / 2

/**
 * A choice of an editor drawn by [content] in 40 dp within a 48 dp target: a colour in a circle, a picture in a
 * rounded square. A hairline keeps a dark colour visible on a dark editor, and the chosen one wears a ring just
 * outside it. A faint swatch still answers its tap, so that the caller can refuse it.
 */
@Composable
fun NrSwatch(spec: NrSwatchSpec, onClick: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit) {
    val colors = materialAppearance().colors
    val ring = if (spec.selected) colors.ink else Color.Transparent
    val shape = if (spec.picture) NrShape.medium else NrShape.circle
    val inner = if (spec.picture) NrShape.small else NrShape.circle

    val diameter = if (spec.palette == null) SWATCH else NrSize.touch

    Box(modifier.size(NrSize.touch).clip(shape)
        .selectable(spec.selected, enabled = spec.enabled, role = Role.RadioButton, onClick = onClick)
        .semantics { contentDescription = spec.description }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(diameter).border(NrLayout.focusStroke, ring, shape))
        Box(Modifier.size(diameter).padding(NrSpace.xs).clip(inner).swatchFill(spec, colors.outline, inner),
            contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * What a swatch says and how it stands: chosen, or drawn faint when it does not apply. A [picture] swatch is a rounded
 * square. A [palette] fills the larger profile choice, which cannot be selected while a save is in flight.
 */
data class NrSwatchSpec(val description: String, val selected: Boolean = false, val dimmed: Boolean = false,
    val picture: Boolean = false, val palette: Brush? = null, val enabled: Boolean = true)

private fun Modifier.swatchFill(spec: NrSwatchSpec, outline: Color, shape: Shape): Modifier =
    if (spec.palette != null) background(spec.palette)
    else border(NrLayout.hairline, outline, shape).alpha(if (spec.dimmed) Opacity.disabledInk else 1f)
