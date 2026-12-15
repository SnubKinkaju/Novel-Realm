// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationChoice
import com.novelrealm.mobile.feature.settings.group.settingsFeedback

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
@Composable
internal fun LibrarySettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory)) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reload = { viewModel.onAction(LibrarySettingsAction.Refresh) }
    ReloadEffect(onStart = reload)

    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.settings_library_title), onBack),
        libraryPreferences(state, { it.resolve(context) }, viewModel::onAction), modifier,
        settingsFeedback(true, state.error, reload))
}

@Composable
internal fun librarySearchScreen(
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory),
): List<Preference> {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadEffect { viewModel.onAction(LibrarySettingsAction.Refresh) }

    return libraryPreferences(state, { it.resolve(context) }) {}
}

/**
 * The display of the library, then Mihon's « Catégories » group: the shelf of new novels, and the sort per shelf; then
 * Mihon's « Global update ». Until the account answers, the shelf of new novels shows the server's default, disabled,
 * so no row moves.
 */
internal fun libraryPreferences(state: LibrarySettingsUiState, label: (UiText) -> String,
    onAction: (LibrarySettingsAction) -> Unit):
    List<Preference> {
    val destination = ShelfDestinationChoice(state.shelves, state.preference)
    val editable = !state.busy && state.preference != null

    return listOf(
        Preference.Group(label(UiText.Resource(R.string.settings_library_display_title)), listOf(
            Preference.Choice(label(UiText.Resource(R.string.settings_library_display_mode_label)), state.layout,
                LibraryLayout.labels.mapValues { label(UiText.Resource(it.value)) },
                { onAction(LibrarySettingsAction.Layout(it)) }),
        )),
        Preference.Group(label(UiText.Resource(R.string.settings_shelves_title)), listOf(
            Preference.Choice(label(UiText.Resource(R.string.ui_shelf_destination_title)), destination.selected,
                destination.entries.mapValues { label(it.value) },
                { onAction(LibrarySettingsAction.Destination(it)) }, PreferenceOptions(enabled = editable)),
            Preference.Switch(label(UiText.Resource(R.string.settings_shelf_sort_summary)), state.perCategorySort,
                { onAction(LibrarySettingsAction.PerCategorySort(it)) }),
        )),
        libraryUpdatePreferences(state, label, onAction),
    )
}
