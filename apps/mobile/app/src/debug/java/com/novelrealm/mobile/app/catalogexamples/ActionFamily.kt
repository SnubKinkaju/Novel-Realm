package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconKind
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val ActionFamily = CatalogFamily("Boutons") {
    val appearance = this

    var saved by rememberSaveable { mutableStateOf(false) }
    var state by rememberSaveable { mutableStateOf(NrButtonStatus.Ready) }
    val toggle = { saved = !saved }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        CatalogButtonState(state) { state = it }
        NrButton(NrButtonSpec("Reprendre la lecture", state = state, icon = Icons.Outlined.PlayArrow), toggle, owner =
            appearance)
        NrButton(NrButtonSpec("Ajouter à la bibliothèque", NrButtonKind.Secondary, state), toggle, owner = appearance)
        NrButton(NrButtonSpec("Enregistrer le passage", NrButtonKind.Tonal, state), toggle, owner = appearance)
        NrButton(NrButtonSpec("Voir le chapitre", NrButtonKind.Text, state), toggle, owner = appearance)
        NrButton(NrButtonSpec("Retirer de l’historique", NrButtonKind.Destructive, state,
            Icons.Outlined.DeleteOutline), toggle, owner = appearance)
        NrText(NrTextRole.Section, "Actions compactes")
        Row {
            NrIconButton(NrIconButtonSpec("Marquer le passage",
                if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                state = state, checked = saved), toggle, owner = appearance)
            NrIconButton(NrIconButtonSpec("Reprendre", Icons.Outlined.PlayArrow, NrIconKind.Tonal, state), toggle,
                owner = appearance)
            NrIconButton(NrIconButtonSpec("Retirer", Icons.Outlined.DeleteOutline, NrIconKind.Danger, state), toggle,
                owner = appearance)
        }
    }
}

@androidx.compose.runtime.Composable
private fun CatalogButtonState(selected: NrButtonStatus, change: (NrButtonStatus) -> Unit) {
    com.novelrealm.mobile.app.catalog.CatalogChoices("État", listOf("Prêt", "Désactivé", "En cours"),
        selected.ordinal) {
        change(NrButtonStatus.entries[it])
    }
}
