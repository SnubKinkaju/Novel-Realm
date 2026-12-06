// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.reader.style

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.data.preferences.ReaderFont
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.choice.NrSegments
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.preference.SwitchPreferenceWidget
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.feature.reader.settings.readerLayoutSliders

private const val LARGE_TYPE = 1.35f
private const val MAX_SHEET_FRACTION = 0.78f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderSettingsSheet(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate,
    onReset: () -> Unit, onDismiss: () -> Unit) =
    materialAppearance().ReaderSettingsSheet(prefs, onUpdate, onReset, onDismiss)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NrAppearance.ReaderSettingsSheet(prefs: ReaderPreferences, onUpdate: ReaderPreferencesUpdate,
    onReset: () -> Unit, onDismiss: () -> Unit) {
    val appearance = this

    BoxWithConstraints {
        val limit = maxHeight * MAX_SHEET_FRACTION
        appearance.AdaptiveSheet(onDismiss) {
            Column(Modifier.fillMaxWidth().heightIn(max = limit).semantics { paneTitle = "Réglages de lecture" }) {
                AppBar("Réglages de lecture", options = AppBarOptions(windowInsets = WindowInsets(0), actions = {
                    NrIconButton(NrIconButtonSpec("Fermer", Icons.Outlined.Close), onDismiss, owner = appearance)
                }))

                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    PaperChoices(prefs.theme) { theme -> onUpdate { it.copy(theme = theme) } }
                    appearance.ReaderTypography(prefs, onUpdate)
                    ReaderSwitches(prefs, onUpdate)
                    appearance.NrListRow(NrRowSpec("Rétablir les réglages par défaut",
                        enabled = prefs != ReaderPreferences.DEFAULT, onClick = onReset))
                }
            }
        }
    }
}

@Composable
private fun PaperChoices(selected: ReaderTheme, onSelect: (ReaderTheme) -> Unit) {
    val columns = if (LocalDensity.current.fontScale >= LARGE_TYPE) 2 else ReaderTheme.entries.size
    val haptics = rememberNrHaptics()
    ListGroupHeader("Papier")
    Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = NrSpace.lg).padding(bottom = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        ReaderTheme.entries.chunked(columns).forEach { themes ->
            Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
                themes.forEach { theme ->
                    PaperChoice(theme, theme == selected, {
                        if (theme != selected) {
                            haptics.tick()
                            onSelect(theme)
                        }
                    }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PaperChoice(theme: ReaderTheme, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier) {
    val (paper, ink) = readerColors(theme)
    val colors = MaterialTheme.colorScheme
    val stroke = if (selected) NrLayout.focusStroke else NrLayout.hairline
    val outline = if (selected) colors.primary else colors.outline
    Column(modifier.clip(NrShape.small).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().heightIn(min = NrSize.touch).background(paper, NrShape.small)
            .border(stroke, outline, NrShape.small), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                if (selected) NrIcon(NrIconSpec(Icons.Filled.Check))
                else NrText(NrTextRole.Label, "Aa", Modifier.clearAndSetSemantics {})
            }
        }

        NrText(NrTextRole.Meta, theme.label)
    }
}

@Composable
private fun NrAppearance.ReaderTypography(prefs: ReaderPreferences, update: ReaderPreferencesUpdate) {
    ListGroupHeader("Police")
    NrSegments(NrChoiceGroup(ReaderFont.entries.map { NrChoice(it, it.label) }, prefs.font),
        { font -> update { it.copy(font = font) } }, Modifier.padding(horizontal = NrSpace.lg), owner =
            this@ReaderTypography)
    PreferenceSlider(SliderSetting("Taille du texte", "${prefs.fontSize} sp", ReaderSlider.FONT_SIZE), prefs, update)
    readerLayoutSliders(prefs).forEach { PreferenceSlider(it, prefs, update) }
    ReaderJustification(prefs, update)
}

@Composable
private fun ReaderSwitches(prefs: ReaderPreferences, update: ReaderPreferencesUpdate) {
    ListGroupHeader("Écran")
    ReaderDisplaySwitches(prefs, update)
    ListGroupHeader("Discussions")
    ReaderDiscussionSwitches(prefs, update)
}

@Composable
internal fun ReaderJustification(prefs: ReaderPreferences, update: ReaderPreferencesUpdate) {
    SwitchPreferenceWidget("Justifier le texte", prefs.justify, { value -> update { it.copy(justify = value) } })
}

@Composable
internal fun ReaderDisplaySwitches(prefs: ReaderPreferences, update: ReaderPreferencesUpdate) {
    SwitchPreferenceWidget("Garder l’écran allumé", prefs.keepScreenOn,
        { value -> update { it.copy(keepScreenOn = value) } })
    SwitchPreferenceWidget("Plein écran", prefs.fullscreen, { value -> update { it.copy(fullscreen = value) } })
}

@Composable
internal fun ReaderDiscussionSwitches(prefs: ReaderPreferences, update: ReaderPreferencesUpdate) {
    SwitchPreferenceWidget("Commentaires dans le texte", prefs.inTextComments,
        { value -> update { it.copy(inTextComments = value) } })
    SwitchPreferenceWidget("Réactions sous les paragraphes", prefs.inTextReactions,
        { value -> update { it.copy(inTextReactions = value) } })
}
