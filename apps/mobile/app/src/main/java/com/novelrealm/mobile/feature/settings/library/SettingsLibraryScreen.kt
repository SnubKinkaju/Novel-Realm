// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// app/src/main/java/eu/kanade/presentation/more/settings/screen/SettingsLibraryScreen.kt.
// Modified for Novel Realm: the display mode first, as the library's own settings start; the categories' group reads
// the categories by uuid for the default one. The swipe labels follow the direction of the layout.
package com.novelrealm.mobile.feature.settings.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold

@Composable
internal fun SettingsLibraryScreen(navigation: SettingsLibraryNavigation, modifier: Modifier = Modifier,
    viewModel: SettingsLibraryViewModel = viewModel(factory = SettingsLibraryViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.settings_library_title), navigation.onBack),
        libraryPreferences(state, navigation.onEditCategories, viewModel::onAction), modifier)
}

@Composable
internal fun librarySearchScreen(
    viewModel: SettingsLibraryViewModel = viewModel(factory = SettingsLibraryViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return libraryPreferences(state, {}) {}
}

/** The display, categories, global update and chapter gestures of the library. */
@Composable
internal fun libraryPreferences(state: SettingsLibraryUiState, onEditCategories: () -> Unit,
    onAction: (SettingsLibraryAction) -> Unit): List<Preference> = listOf(
    Preference.Group(stringResource(R.string.settings_library_display_title), listOf(
        Preference.Choice(stringResource(R.string.settings_library_display_mode_label), state.displayMode,
            displayModeLabels(), { onAction(SettingsLibraryAction.SetDisplayMode(it)) }),
    )),
    categoriesGroup(state, onEditCategories, onAction),
    libraryUpdateGroup(state, onAction),
    chapterSwipesGroup(state.swipes, onAction),
)

@Composable
private fun categoriesGroup(state: SettingsLibraryUiState, onEditCategories: () -> Unit,
    onAction: (SettingsLibraryAction) -> Unit): Preference.Group {
    val count = state.categories.size
    val choice = state.categoryDefault
    val entries = linkedMapOf(ASK_CATEGORY to stringResource(R.string.ui_shelf_destination_ask_label),
        "" to stringResource(R.string.library_default_shelf_label)) + state.categories.associate { it.uuid to it.name }

    return Preference.Group(stringResource(R.string.settings_shelves_title), listOf(
        Preference.Text(stringResource(R.string.library_manage_shelves_label), PreferenceOptions(
            subtitle = pluralStringResource(R.plurals.settings_library_shelves_count, count, count)),
            onClick = onEditCategories),
        Preference.Choice(stringResource(R.string.ui_shelf_destination_title),
            if (choice.ask) ASK_CATEGORY else choice.defaultCategory.takeIf { it in entries }.orEmpty(), entries,
            { onAction(SettingsLibraryAction.SetDefaultCategory(it)) }),
        Preference.Switch(stringResource(R.string.settings_shelf_sort_summary), state.categorizedDisplay,
            { onAction(SettingsLibraryAction.SetCategorizedDisplay(it)) }),
    ))
}

@Composable
@ReadOnlyComposable
private fun displayModeLabels(): Map<LibraryDisplayMode, String> = linkedMapOf(
    LibraryDisplayMode.CompactGrid to stringResource(R.string.ui_library_layout_compact_label),
    LibraryDisplayMode.ComfortableGrid to stringResource(R.string.ui_library_layout_spacious_label),
    LibraryDisplayMode.CoverOnlyGrid to stringResource(R.string.ui_library_layout_covers_label),
    LibraryDisplayMode.List to stringResource(R.string.ui_library_layout_list_label),
)

@Composable
private fun chapterSwipesGroup(swipes: ChapterSwipeChoices,
    onAction: (SettingsLibraryAction) -> Unit): Preference.Group {
    val entries = linkedMapOf(
        ChapterSwipe.Disabled to stringResource(R.string.settings_chapter_swipe_none),
        ChapterSwipe.ToggleBookmark to stringResource(R.string.settings_chapter_swipe_bookmark),
        ChapterSwipe.ToggleRead to stringResource(R.string.settings_chapter_swipe_read),
        ChapterSwipe.Download to stringResource(R.string.settings_chapter_swipe_download),
    )

    val left = stringResource(R.string.settings_chapter_swipe_left)
    val right = stringResource(R.string.settings_chapter_swipe_right)
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr

    return Preference.Group(stringResource(R.string.settings_chapter_swipes_title), listOf(
        Preference.Choice(if (ltr) left else right, swipes.toStart, entries,
            { onAction(SettingsLibraryAction.SetSwipeToStart(it)) }),
        Preference.Choice(if (ltr) right else left, swipes.toEnd, entries,
            { onAction(SettingsLibraryAction.SetSwipeToEnd(it)) }),
    ))
}
