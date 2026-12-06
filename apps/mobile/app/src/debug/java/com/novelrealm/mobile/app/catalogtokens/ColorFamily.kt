package com.novelrealm.mobile.app.catalogtokens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal val ColorFamily = CatalogFamily("Couleurs") {
    val colors = this.colors
    val pairs = with(colors) {
        listOf(CatalogColor("Action principale", onAccentFill, accentFill), CatalogColor("Sélection",
            accentInk, accentSoft),
            CatalogColor("Page", inkMuted, canvas), CatalogColor("Surface", ink, surface),
            CatalogColor("Surface discrète", inkOnSubtle, surfaceSubtle), CatalogColor("Surface surélevée",
                accentInk, surfaceRaised),
            CatalogColor("Succès", successInk, successSurface), CatalogColor("Avertissement", warningInk,
                warningSurface),
            CatalogColor("Danger", dangerInk, dangerSurface))
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        pairs.forEach { pair ->
            Text(pair.name, Modifier.fillMaxWidth().background(pair.surface, NrShape.medium).padding(NrSpace.lg),
                color = pair.foreground, style = MaterialTheme.typography.labelLarge)
        }
    }
}
