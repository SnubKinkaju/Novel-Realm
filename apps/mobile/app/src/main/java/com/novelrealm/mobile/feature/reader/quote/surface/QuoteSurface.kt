package com.novelrealm.mobile.feature.reader.quote.surface

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec

@Composable
internal fun QuoteSurface(modifier: Modifier = Modifier, shape: Shape = NrShape.large,
    content: @Composable () -> Unit) {
    NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, shape, NrElevation.menu, outlined = true), modifier,
        content = content)
}
