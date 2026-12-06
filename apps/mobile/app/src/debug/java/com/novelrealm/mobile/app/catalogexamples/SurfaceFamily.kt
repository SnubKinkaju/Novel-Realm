package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val SurfaceFamily = CatalogFamily("Surfaces et séparateurs") {
    val labels = listOf("Page", "Carte", "Groupe de commandes", "Panneau surélevé")

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrSurfaceRole.entries.zip(labels).forEach { (role, title) ->
            if (role == NrSurfaceRole.Raised) NrDivider()

            val elevation = if (role == NrSurfaceRole.Raised) NrElevation.menu else NrElevation.flat
            NrSurface(NrSurfaceSpec(role, elevation = elevation, outlined = role == NrSurfaceRole.Surface),
                Modifier.fillMaxWidth()) {
                NrText(NrTextRole.Section, title, Modifier.padding(NrSpace.xl))
            }
        }
    }
}
