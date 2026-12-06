package com.novelrealm.mobile.core.designsystem.surface

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout

enum class NrSurfaceRole { Canvas, Surface, Subtle, Raised }

data class NrSurfaceSpec(
    val role: NrSurfaceRole = NrSurfaceRole.Surface,
    val shape: Shape = NrShape.large,
    val elevation: Dp = NrElevation.flat,
    val outlined: Boolean = false,
)

@Composable
fun NrSurface(spec: NrSurfaceSpec, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background = when (spec.role) {
        NrSurfaceRole.Canvas -> colors.background
        NrSurfaceRole.Surface -> colors.surface
        NrSurfaceRole.Subtle -> colors.surfaceVariant
        NrSurfaceRole.Raised -> colors.surfaceContainerHigh
    }

    Surface(
        modifier = modifier,
        color = background,
        contentColor = colors.onSurface,
        shape = spec.shape,
        border = if (spec.outlined) BorderStroke(NrLayout.hairline, colors.outlineVariant) else null,
        tonalElevation = NrElevation.flat,
        shadowElevation = spec.elevation,
        content = content,
    )
}

@Composable
fun NrDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = NrLayout.hairline,
        color = MaterialTheme.colorScheme.outlineVariant)
}
