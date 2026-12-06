// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationChoice
import com.novelrealm.mobile.feature.settings.group.settingsFeedback

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
@Composable
internal fun LibrarySettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reload = { viewModel.onAction(LibrarySettingsAction.Refresh) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reload() }

    PreferenceScaffold(NrTopBarSpec("Bibliothèque", onBack), libraryPreferences(state, viewModel::onAction), modifier,
        settingsFeedback(true, state.error, reload))
}

@Composable
internal fun librarySearchScreen(
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(LibrarySettingsAction.Refresh) }

    return libraryPreferences(state) {}
}

/**
 * The display of the library, then Mihon's « Catégories » group: the shelf of new novels, and the sort per shelf.
 * Until the account answers, the shelf of new novels shows the server's default, disabled, so no row moves.
 */
internal fun libraryPreferences(state: LibrarySettingsUiState, onAction: (LibrarySettingsAction) -> Unit):
    List<Preference> {
    val destination = ShelfDestinationChoice(state.shelves, state.preference)
    val editable = !state.busy && state.preference != null

    return listOf(
        Preference.Group("Affichage", listOf(
            Preference.Choice("Mode d’affichage", state.layout, LibraryLayout.labels,
                { onAction(LibrarySettingsAction.Layout(it)) }),
        )),
        Preference.Group("Étagères", listOf(
            Preference.Choice(ShelfDestinationChoice.TITLE, destination.selected, destination.entries,
                { onAction(LibrarySettingsAction.Destination(it)) }, PreferenceOptions(enabled = editable)),
            Preference.Switch("Rendre les réglages de tri propres à chaque étagère", state.perCategorySort,
                { onAction(LibrarySettingsAction.PerCategorySort(it)) }),
        )),
    )
}
