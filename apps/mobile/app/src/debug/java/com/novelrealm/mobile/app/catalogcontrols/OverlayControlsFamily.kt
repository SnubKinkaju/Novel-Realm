package com.novelrealm.mobile.app.catalogcontrols

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val OverlayControlsFamily = CatalogFamily("Lecture et discussion", "overlays") {
    val appearance = this

    var overlay by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var cleared by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(NrSpace.lg), verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrText(NrTextRole.Display, "La vigie")
        NrText(NrTextRole.Body,
            "La mer s’était retirée pendant la nuit. Au matin, il ne restait sur la grève que les traces de leurs pas.")
        NrButton(NrButtonSpec("Discuter du passage", NrButtonKind.Tonal), { overlay = "sheet" }, owner = appearance)

        if (!cleared) NrButton(NrButtonSpec("Effacer tout l’historique", NrButtonKind.Text), { overlay = "confirm" },
            owner = appearance)
    }

    when (overlay) {
        "sheet" -> appearance.NrSheet(NrSheetSpec("Ce passage"), { overlay = "" }) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(NrSpace.lg),
                verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
                listOf("La lumière change le sens de cette scène.", "J’ai relu la première phrase.", "Même impression.")
                    .forEachIndexed { index, text ->
                        item { NrText(NrTextRole.Label, listOf("Camille", "Mina", "Alix")[index])
                        NrText(NrTextRole.Body, text) }
                    }
            }

            NrTextField(NrFieldModel(draft, "Votre réponse"), NrFieldEvents({ draft = it }),
                Modifier.padding(NrSpace.lg), owner = appearance)
        }
        "confirm" -> NrConfirmDialog(NrConfirmation("Effacer tout l’historique ?",
            "Votre historique et votre progression seront définitivement effacés.", "Effacer", destructive = true),
            NrConfirmEvents({ cleared = true; overlay = "" }, { overlay = "" }), owner = appearance)
    }
}
