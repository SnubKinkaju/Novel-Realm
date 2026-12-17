package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.color.NrPaper
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceTint
import com.novelrealm.mobile.core.designsystem.surface.NrVerticalDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val SurfaceFamily = CatalogFamily("Surfaces et séparateurs") {
    var dark by rememberSaveable { mutableStateOf(false) }
    val paper = if (dark) NrPaper.Dark else NrPaper.Sepia

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrSurfaceRole.entries.forEach { role ->
            val elevation = when (role) {
                NrSurfaceRole.Raised -> NrElevation.menu
                NrSurfaceRole.Overlay -> NrElevation.modal
                else -> NrElevation.flat
            }

            NrSurface(NrSurfaceSpec(role, elevation = elevation, outlined = role == NrSurfaceRole.Surface),
                Modifier.fillMaxWidth()) {
                NrText(NrTextRole.Section, role.label(), Modifier.padding(NrSpace.xl))
            }
        }

        NrDivider()
        NrSurface(NrSurfaceSpec(tint = NrSurfaceTint(paper.background, paper.ink)), Modifier.fillMaxWidth(),
            onClick = { dark = !dark }) {
            Row(Modifier.padding(NrSpace.lg), horizontalArrangement = Arrangement.spacedBy(NrSpace.md),
                verticalAlignment = Alignment.CenterVertically) {
                NrText(NrTextRole.Label, if (dark) "Sombre" else "Sépia")
                NrVerticalDivider(Modifier.height(NrSize.iconInline))
                NrText(NrTextRole.Body, "Changer le fond de lecture")
            }
        }
    }
}

private fun NrSurfaceRole.label(): String = when (this) {
    NrSurfaceRole.Canvas -> "Page"
    NrSurfaceRole.Surface -> "Carte"
    NrSurfaceRole.Subtle -> "Groupe de commandes"
    NrSurfaceRole.Raised -> "Panneau surélevé"
    NrSurfaceRole.Overlay -> "Fenêtre contextuelle"
    NrSurfaceRole.Primary -> "Action principale"
    NrSurfaceRole.Inverse -> "Contraste inversé"
    NrSurfaceRole.Accent -> "Accent"
    NrSurfaceRole.Transparent -> "Fond transparent"
}
