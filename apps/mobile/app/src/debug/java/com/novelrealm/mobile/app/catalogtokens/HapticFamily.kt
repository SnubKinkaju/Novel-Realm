package com.novelrealm.mobile.app.catalogtokens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

internal val HapticFamily = CatalogFamily("Retours tactiles") {
    val feedback = rememberNrHaptics()
    val gestures = listOf("Appui long" to feedback::longPress, "Passage de mot" to feedback::textHandleMove,
        "Franchissement de seuil" to feedback::tick, "Confirmation" to feedback::confirm)

    Column(Modifier.padding(NrSpace.lg), verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        gestures.forEach { (name, perform) -> NrButton(NrButtonSpec(name, NrButtonKind.Secondary), perform, owner =
            this@CatalogFamily) }
    }
}
