package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val TypeFamily = CatalogFamily("Typographie") {
    val samples = listOf("Les Marées d’Ardent", "Bibliothèque", "Votre collection", "Cette semaine", "Le Sommet rouge",
        "La mer s’était retirée pendant la nuit.", "Le prochain chapitre est disponible.",
            "Reprendre la lecture", "Chapitre 12 sur 40")

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrTextRole.entries.zip(samples).forEach { (role, example) -> NrText(role, example) }
    }
}
