// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.reader.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.data.preferences.ReaderFont
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderSetting as PreferenceSliderSetting
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.reader.style.ReaderPreferencesUpdate
import com.novelrealm.mobile.feature.reader.style.ReaderPreview
import com.novelrealm.mobile.feature.reader.style.ReaderSlider
import com.novelrealm.mobile.feature.reader.style.SliderSetting
import kotlin.math.roundToInt

@Composable
fun ReaderSettingsScreen(navigation: ReaderSettingsNavigation, modifier: Modifier = Modifier,
    viewModel: ReaderSettingsViewModel = viewModel(factory = ReaderSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PreferenceScaffold(NrTopBarSpec("Lecteur", navigation.onBack), readerPreferences(state, viewModel::onAction),
        modifier)
}

@Composable
internal fun readerSearchScreen(
    viewModel: ReaderSettingsViewModel = viewModel(factory = ReaderSettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return readerPreferences(state) {}
}

/**
 * The page of the text and a preview of it, then the screen, the discussions and their spoilers, and the way back to
 * the defaults.
 */
internal fun readerPreferences(state: ReaderSettingsUiState, onAction: (ReaderSettingsAction) -> Unit):
    List<Preference> {
    val prefs = state.preferences
    val update: ReaderPreferencesUpdate = { onAction(ReaderSettingsAction.Update(it)) }
    val reset = state.resetId
    val size = SliderSetting("Taille du texte", "${prefs.fontSize} sp", ReaderSlider.FONT_SIZE)

    return listOf(
        Preference.Group("Affichage", listOf(
            Preference.Choice("Fond de lecture", prefs.theme, ReaderTheme.entries.associateWith { it.label },
                { theme -> update { it.copy(theme = theme) } }),
            Preference.Choice("Police", prefs.font, ReaderFont.entries.associateWith { it.label },
                { font -> update { it.copy(font = font) } }),
        ) + (listOf(size) + readerLayoutSliders(prefs)).map { slider(it, prefs, update) } + listOf(
            Preference.Custom("Aperçu") {
                ReaderPreview(prefs, Modifier.padding(vertical = MaterialTheme.padding.small))
            },
            Preference.Switch("Justifier le texte", prefs.justify, { value -> update { it.copy(justify = value) } }),
        )),
        Preference.Group("Écran", listOf(
            Preference.Switch("Garder l’écran allumé", prefs.keepScreenOn,
                { value -> update { it.copy(keepScreenOn = value) } }),
            Preference.Switch("Plein écran", prefs.fullscreen, { value -> update { it.copy(fullscreen = value) } }),
        )),
        Preference.Group("Discussions", listOf(
            Preference.Switch("Commentaires dans le texte", prefs.inTextComments,
                { value -> update { it.copy(inTextComments = value) } }),
            Preference.Switch("Réactions sous les paragraphes", prefs.inTextReactions,
                { value -> update { it.copy(inTextReactions = value) } }),
        ) + listOfNotNull(state.spoilers?.let { mode ->
            Preference.Choice("Masquer les spoilers", mode, SPOILER_MODES,
                { onAction(ReaderSettingsAction.Spoilers(it)) })
        })),
        Preference.Text(if (reset == null) "Rétablir les réglages par défaut" else "Annuler la réinitialisation",
            PreferenceOptions(enabled = reset != null || !state.isDefault), onClick = {
                onAction(reset?.let { ReaderSettingsAction.ResolveReset(it, true) } ?: ReaderSettingsAction.Reset)
            }),
    )
}

private val SPOILER_MODES = mapOf(
    SpoilerMode.READING to "Selon ma lecture",
    SpoilerMode.ALWAYS to "Toujours",
    SpoilerMode.NEVER to "Jamais",
)

/** A slider of the reader, on the positions of its steps, as the settings draw sliders. */
private fun slider(setting: SliderSetting, prefs: ReaderPreferences, update: ReaderPreferencesUpdate):
    Preference.Slider {
    val slider = setting.slider
    val intervals = slider.steps + 1
    val stepSize = (slider.range.endInclusive - slider.range.start) / intervals
    val position = ((slider.read(prefs) - slider.range.start) / stepSize).roundToInt()

    return Preference.Slider(PreferenceSliderSetting(setting.label, 0..intervals, valueText = setting.valueLabel),
        position, { index -> update { slider.write(it, slider.range.start + index * stepSize) } })
}
