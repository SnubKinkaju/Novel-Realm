// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/library/LibrarySettingsDialog.kt
// (FilterPage, SortPage and DisplayPage).
// Modified for Novel Realm: no trackers and no local badge; the filter of the release period shown while the smart
// update skips the novels outside it; the kit's rows and slider.
package com.novelrealm.mobile.feature.library.settings

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.chip.NrFilterChip
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePill
import com.novelrealm.mobile.core.designsystem.settingsitem.BaseSortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import com.novelrealm.mobile.core.designsystem.settingsitem.HeadingItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderItem
import com.novelrealm.mobile.core.designsystem.settingsitem.SliderSetting
import com.novelrealm.mobile.core.designsystem.settingsitem.SortItem
import com.novelrealm.mobile.core.designsystem.settingsitem.TriStateItem
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialogPaddings
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.WrappingRow
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.preference.library.LibrarySort
import com.novelrealm.mobile.feature.library.pipeline.sort

private const val MAX_COLUMNS = 10

private val filterLabels = listOf(
    LibraryFilter.Unread to R.string.library_filter_unread_label,
    LibraryFilter.Started to R.string.library_filter_started_label,
    LibraryFilter.Bookmarked to R.string.library_filter_bookmarked_label,
    LibraryFilter.Completed to R.string.library_filter_completed_label,
)

private val sortLabels = listOf(
    LibrarySort.Type.Alphabetical to R.string.library_sort_title,
    LibrarySort.Type.TotalChapters to R.string.library_sort_total_chapters,
    LibrarySort.Type.LastRead to R.string.library_sort_last_read,
    LibrarySort.Type.LastUpdate to R.string.library_sort_last_update,
    LibrarySort.Type.UnreadCount to R.string.library_sort_unread,
    LibrarySort.Type.LatestChapter to R.string.library_sort_latest_chapter,
    LibrarySort.Type.ChapterFetchDate to R.string.library_sort_chapter_fetch_date,
    LibrarySort.Type.DateAdded to R.string.library_sort_date_added,
    LibrarySort.Type.Random to R.string.library_sort_random,
)

private val displayModes = listOf(
    LibraryDisplayMode.CompactGrid to R.string.ui_library_layout_compact_label,
    LibraryDisplayMode.ComfortableGrid to R.string.ui_library_layout_spacious_label,
    LibraryDisplayMode.CoverOnlyGrid to R.string.ui_library_layout_covers_label,
    LibraryDisplayMode.List to R.string.ui_library_layout_list_label,
)

private val badgeOptions = listOf(
    LibraryDisplayOption.DownloadBadge to R.string.library_display_downloaded_chapters_label,
    LibraryDisplayOption.UnreadBadge to R.string.library_display_unread_chapters_label,
    LibraryDisplayOption.LanguageBadge to R.string.library_display_language_label,
    LibraryDisplayOption.ContinueButton to R.string.library_display_resume_button_label,
)

private val tabOptions = listOf(
    LibraryDisplayOption.CategoryTabs to R.string.library_display_category_tabs_label,
    LibraryDisplayOption.CategoryCount to R.string.library_display_tab_counts_label,
)

@Composable
internal fun FilterPage(state: LibrarySettingsUiState, onAction: (LibrarySettingsAction) -> Unit) {
    val item = state.item
    val filters = item.filters
    val toggle = { filter: LibraryFilter ->
        { _: FilterChoice -> onAction(LibrarySettingsAction.ToggleFilter(filter)) }
    }

    val downloaded = if (item.globalFilterDownloaded) TriStateFilter.ENABLED_IS else filters.downloaded

    TriStateItem(stringResource(R.string.library_filter_downloaded_label), downloaded.choice(),
        toggle(LibraryFilter.Downloaded).takeUnless { item.globalFilterDownloaded })

    val values = mapOf(LibraryFilter.Unread to filters.unread, LibraryFilter.Started to filters.started,
        LibraryFilter.Bookmarked to filters.bookmarked, LibraryFilter.Completed to filters.completed)

    filterLabels.forEach { (filter, label) ->
        TriStateItem(stringResource(label), values.getValue(filter).choice(), toggle(filter))
    }

    if (item.skipOutsideReleasePeriod) {
        TriStateItem(stringResource(R.string.library_filter_interval_custom_label), filters.intervalCustom.choice(),
            toggle(LibraryFilter.IntervalCustom))
    }
}

@Composable
internal fun SortPage(category: Category?, onAction: (LibrarySettingsAction) -> Unit) {
    val sortingMode = category.sort.type
    val sortDescending = !category.sort.isAscending
    val set = { type: LibrarySort.Type, direction: LibrarySort.Direction ->
        onAction(LibrarySettingsAction.SetSort(category?.id, type, direction))
    }

    sortLabels.forEach { (mode, label) ->
        if (mode == LibrarySort.Type.Random) {
            BaseSortItem(stringResource(label), Icons.Rounded.Refresh.takeIf { sortingMode == mode },
                onClick = { set(mode, LibrarySort.Direction.Ascending) })

            return@forEach
        }

        SortItem(stringResource(label), sortDescending.takeIf { sortingMode == mode }, onClick = {
            // A tap on the order shown turns its direction; another order keeps the direction
            val descending = if (sortingMode == mode) !sortDescending else sortDescending

            set(mode, if (descending) LibrarySort.Direction.Descending else LibrarySort.Direction.Ascending)
        })
    }
}

@Composable
internal fun DisplayPage(state: LibrarySettingsUiState, onAction: (LibrarySettingsAction) -> Unit) {
    val display = state.display

    HeadingItem(stringResource(R.string.common_display_mode_label))
    WrappingRow(NrSpace.sm, Modifier.fillMaxWidth().padding(start = TabbedDialogPaddings.Horizontal,
        end = TabbedDialogPaddings.Horizontal, bottom = TabbedDialogPaddings.Vertical)) {
        displayModes.forEach { (mode, label) ->
            NrFilterChip(NrTogglePill(stringResource(label), display.displayMode == mode),
                { onAction(LibrarySettingsAction.SetDisplayMode(mode)) })
        }
    }

    if (display.displayMode != LibraryDisplayMode.List) ColumnsItem(state, onAction)

    HeadingItem(stringResource(R.string.library_display_badges_heading))
    badgeOptions.forEach { (option, label) -> OptionItem(state, option, label, onAction) }

    HeadingItem(stringResource(R.string.library_display_tabs_heading))
    tabOptions.forEach { (option, label) -> OptionItem(state, option, label, onAction) }
}

@Composable
private fun ColumnsItem(state: LibrarySettingsUiState, onAction: (LibrarySettingsAction) -> Unit) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (landscape) state.display.landscapeColumns else state.display.portraitColumns
    val valueText = if (columns > 0) columns.toString() else stringResource(R.string.library_display_auto_label)
    val setting = SliderSetting(stringResource(R.string.library_display_columns_label), 0..MAX_COLUMNS, valueText,
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest)

    SliderItem(setting, columns, { onAction(LibrarySettingsAction.SetColumns(landscape, it)) })
}

@Composable
private fun OptionItem(state: LibrarySettingsUiState, option: LibraryDisplayOption, label: Int,
    onAction: (LibrarySettingsAction) -> Unit) {
    val checked = when (option) {
        LibraryDisplayOption.DownloadBadge -> state.item.downloadBadge
        LibraryDisplayOption.UnreadBadge -> state.item.unreadBadge
        LibraryDisplayOption.LanguageBadge -> state.item.languageBadge
        LibraryDisplayOption.ContinueButton -> state.display.showContinueButton
        LibraryDisplayOption.CategoryTabs -> state.display.showCategoryTabs
        LibraryDisplayOption.CategoryCount -> state.display.showNovelCount
    }

    CheckboxItem(stringResource(label), checked) { onAction(LibrarySettingsAction.Toggle(option)) }
}

private fun TriStateFilter.choice(): FilterChoice = when (this) {
    TriStateFilter.DISABLED -> FilterChoice.Any
    TriStateFilter.ENABLED_IS -> FilterChoice.Include
    TriStateFilter.ENABLED_NOT -> FilterChoice.Exclude
}
