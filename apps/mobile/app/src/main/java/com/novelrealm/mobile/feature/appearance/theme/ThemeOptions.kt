// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.appearance.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.AppTheme
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.designsystem.colorscheme.system.PaletteOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.themepicker.AppThemePicker

/** Mihon's « Thème » group: the mode, the palettes drawn as small apps, pure black in the dark, and the accent. */
internal fun themePreferences(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    appearance: NrAppearance): Preference.Group = Preference.Group("Thème", listOf(
    Preference.Custom("Mode du thème", "Système, clair, sombre") { ThemeModeSelector(state.themeMode, change) },
    Preference.Custom("Thème de l’application", "Palette, couleurs dynamiques") {
        ThemePalettePicker(state, change, appearance)
    },
    Preference.Switch("Noir pur", state.choice.pureBlack, { change(AppearanceAction.SetPureBlack(it)) },
        visible = state.themeMode != ThemeMode.LIGHT),
    Preference.Choice("Couleur d’accent", state.accent, AccentId.entries.associateWith { it.label },
        { change(AppearanceAction.SelectAccent(it)) }, visible = state.choice.theme == AppTheme.DEFAULT),
))

@Composable
private fun ThemeModeSelector(mode: ThemeMode, change: (AppearanceAction) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(MaterialTheme.padding.medium)) {
        ThemeMode.entries.forEachIndexed { index, entry ->
            SegmentedButton(selected = entry == mode, onClick = { change(AppearanceAction.SelectThemeMode(entry)) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size)) { Text(entry.label) }
        }
    }
}

@Composable
private fun ThemePalettePicker(state: AppearanceUiState, change: (AppearanceAction) -> Unit,
    appearance: NrAppearance) {
    val choice = PaletteOptions.fromId(state.choice.theme.id, state.choice.pureBlack)

    AppThemePicker(choice.copy(seed = appearance.choice.seed), { palette ->
        AppTheme.named(palette.id)?.let { change(AppearanceAction.SelectAppTheme(it)) }
    }, appearance = NrAppearance(appearance.dark, AccentPalette.named(state.accent.id), appearance.motion))
}
