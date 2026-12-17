package com.novelrealm.mobile.app.catalogexamples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.chip.NrSuggestionChip
import com.novelrealm.mobile.core.designsystem.choice.NrCheckRow
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.designsystem.choice.NrEditEvents
import com.novelrealm.mobile.core.designsystem.choice.NrEditableRow
import com.novelrealm.mobile.core.designsystem.choice.NrEditableValue
import com.novelrealm.mobile.core.designsystem.choice.NrRadioRow
import com.novelrealm.mobile.core.designsystem.choice.NrSegments
import com.novelrealm.mobile.core.designsystem.choice.NrSwitchRow
import com.novelrealm.mobile.core.designsystem.choice.NrTabs
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgressRing
import com.novelrealm.mobile.core.designsystem.row.NrStickySection
import com.novelrealm.mobile.core.designsystem.slider.NrSeekBar
import com.novelrealm.mobile.core.designsystem.slider.NrSlider
import com.novelrealm.mobile.core.designsystem.slider.NrSliderSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import kotlin.math.roundToInt

private const val DEFAULT_FONT = 18f
private const val INITIAL_PROGRESS = 0.35f
private const val FONT_STEPS = 15
private const val FULL_PERCENT = 100
private val FontRange = 12f..28f

internal val ChoiceFamily = CatalogFamily("Choix", "choices") {
    val appearance = this

    val shelves = listOf(NrChoice("all", "Tous", 12), NrChoice("fav", "Favoris", 3),
        NrChoice("free", "Sans étagère", 2), NrChoice("fantasy", "Fantasy maritime", 5))
    val modes = listOf("Grille", "Dense", "Liste").map { NrChoice(it, it) }
    var tab by rememberSaveable { mutableStateOf("all") }
    var mode by rememberSaveable { mutableStateOf("Grille") }
    var unread by rememberSaveable { mutableStateOf(true) }
    var mixed by rememberSaveable { mutableStateOf(ToggleableState.Indeterminate) }
    var order by rememberSaveable { mutableStateOf("Ajout récent") }
    var label by rememberSaveable { mutableStateOf("Romans de mer") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        NrTabs(NrChoiceGroup(shelves, tab), { tab = it })
        NrStickySection("Présentation")
        NrSegments(NrChoiceGroup(modes, mode), { mode = it }, Modifier.padding(horizontal = NrSpace.lg), owner =
            appearance)
        appearance.NrSwitchRow(NrChoiceRow("Compter les chapitres non lus",
            leading = { NrIcon(NrIconSpec(Icons.Outlined.Notifications)) }), unread, { unread = it })
        appearance.NrCheckRow(NrChoiceRow("Classer dans les favoris"), mixed,
            { mixed = if (mixed == ToggleableState.On) ToggleableState.Off else ToggleableState.On })
        NrStickySection("Trier les romans")
        listOf("Ajout récent", "Titre").forEach { appearance.NrRadioRow(NrChoiceRow(it), it == order, { order = it }) }
        NrEditableRow(NrEditableValue("Étagère", label, draft.takeIf { editing }), NrEditEvents(
            { draft = TextFieldValue(label); editing = true }, { draft = it },
            { label = draft.text.trim(); editing = false }, { editing = false }), owner = appearance)
        NrStickySection("Lecture")
        ReadingControls()
    }
}

@Composable
private fun ReadingControls() {
    var font by rememberSaveable { mutableFloatStateOf(DEFAULT_FONT) }
    var progress by rememberSaveable { mutableFloatStateOf(INITIAL_PROGRESS) }
    val size = "Taille du texte"
    val position = "Position dans le chapitre"
    val percent = (progress * FULL_PERCENT).roundToInt()

    Column(Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        NrText(NrTextRole.Body, "$size · ${font.roundToInt()}")
        NrSlider(NrSliderSpec(size, font.roundToInt().toString(), font, FontRange, steps = FONT_STEPS),
            { font = it })
        NrText(NrTextRole.Body, "$position · $percent %")
        NrSeekBar(position, progress, { progress = it })
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            NrProgressRing(progress)
            NrProgress(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        NrSuggestionChip("Revenir au début", { progress = 0f })
    }
}
