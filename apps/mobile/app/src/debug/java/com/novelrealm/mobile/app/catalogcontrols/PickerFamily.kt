package com.novelrealm.mobile.app.catalogcontrols

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.choice.NrPickerEvents
import com.novelrealm.mobile.core.designsystem.choice.NrPickerMode
import com.novelrealm.mobile.core.designsystem.choice.NrPickerRow
import com.novelrealm.mobile.core.designsystem.choice.NrPickerScreen
import com.novelrealm.mobile.core.designsystem.choice.NrPickerSpec
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance

internal val PickerFamily = CatalogFamily("Filtres du catalogue", "picker", page = { this.PickerExample(it) })

@Composable
private fun NrAppearance.PickerExample(close: () -> Unit) {
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var genre by rememberSaveable { mutableStateOf(listOf("Fantasy maritime")) }
    var status by rememberSaveable { mutableStateOf("Tous") }
    val genres = listOf("Fantasy maritime", "Fantastique", "Science-fiction", "Aventure", "Mystère")
    val statuses = listOf("Tous", "En cours", "Terminé")
    val rows = genres.map { NrPickerRow(it, it, ToggleableState(it in genre), section = "Genres") } +
        statuses.map { NrPickerRow(it, it, ToggleableState(it == status),
            section = "Publication", singleChoice = true) }
    val count = if (genre.isEmpty()) 48 else genre.size * 3

    this.NrPickerScreen(NrPickerSpec("Filtrer les romans", rows, query, NrPickerMode.Mixed,
        apply = NrButtonSpec("Afficher $count romans"), searchLabel = "Rechercher un filtre"),
        NrPickerEvents({ query = it }, {
            if (it in statuses) status = it else genre = if (it in genre) genre - it else genre + it
        }, close, close))
}
