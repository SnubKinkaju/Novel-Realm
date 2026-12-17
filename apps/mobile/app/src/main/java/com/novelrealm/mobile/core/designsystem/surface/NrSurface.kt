package com.novelrealm.mobile.core.designsystem.surface

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

enum class NrSurfaceRole { Canvas, Surface, Subtle, Raised, Overlay, Primary, Inverse, Accent, Transparent }

/** A custom palette supplies the surface and its legible content colour together. */
data class NrSurfaceTint(val canvas: Color, val ink: Color)

data class NrSurfaceSpec(
    val role: NrSurfaceRole = NrSurfaceRole.Surface,
    val shape: Shape = NrShape.large,
    val elevation: Dp = NrElevation.flat,
    val outlined: Boolean = false,
    val tint: NrSurfaceTint? = null,
    val border: BorderStroke? = null,
    val clickLabel: String? = null,
)

@Composable
private fun NrSurfaceSpec.palette(): NrSurfaceTint {
    tint?.let { return it }

    val colors = MaterialTheme.colorScheme

    return when (role) {
        NrSurfaceRole.Canvas -> NrSurfaceTint(colors.background, colors.onBackground)
        NrSurfaceRole.Surface -> NrSurfaceTint(colors.surface, colors.onSurface)
        NrSurfaceRole.Subtle -> NrSurfaceTint(colors.surfaceVariant, colors.onSurface)
        NrSurfaceRole.Raised -> NrSurfaceTint(colors.surfaceContainerHigh, colors.onSurface)
        NrSurfaceRole.Overlay -> NrSurfaceTint(colors.surfaceContainerHighest, colors.onSurface)
        NrSurfaceRole.Primary -> NrSurfaceTint(colors.primary, colors.onPrimary)
        NrSurfaceRole.Inverse -> NrSurfaceTint(colors.inverseSurface, colors.inverseOnSurface)
        NrSurfaceRole.Accent -> with(materialAppearance().colors) { NrSurfaceTint(accentFill, onAccentFill) }
        NrSurfaceRole.Transparent -> NrSurfaceTint(Color.Transparent, LocalContentColor.current)
    }
}

@Composable
@ReadOnlyComposable
private fun NrSurfaceSpec.stroke(): BorderStroke? =
    border ?: if (outlined) BorderStroke(NrLayout.hairline, MaterialTheme.colorScheme.outlineVariant) else null

@Composable
fun NrSurface(spec: NrSurfaceSpec, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit) {
    val tint = spec.palette()
    val border = spec.stroke()

    if (onClick == null) {
        Surface(modifier = modifier, color = tint.canvas, contentColor = tint.ink, shape = spec.shape,
            border = border, tonalElevation = NrElevation.flat, shadowElevation = spec.elevation,
            content = content)
    } else {
        val target = if (spec.clickLabel == null) modifier else modifier.semantics {
            role = Role.Button
            onClick(label = spec.clickLabel, action = null)
        }

        Surface(onClick = onClick, modifier = target, color = tint.canvas, contentColor = tint.ink,
            shape = spec.shape, border = border, tonalElevation = NrElevation.flat,
            shadowElevation = spec.elevation, content = content)
    }
}

@Composable
fun NrDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = NrLayout.hairline,
        color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun NrVerticalDivider(modifier: Modifier = Modifier) {
    VerticalDivider(modifier = modifier, thickness = NrLayout.hairline,
        color = MaterialTheme.colorScheme.outlineVariant)
}
