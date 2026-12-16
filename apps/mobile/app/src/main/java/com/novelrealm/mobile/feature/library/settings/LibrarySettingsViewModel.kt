// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/library/LibrarySettingsViewModel.kt.
// Modified for Novel Realm: no trackers; the preferences shown through one state and changed through one entry
// rather than read by the sheet itself, that state starting from the preferences' current values.
package com.novelrealm.mobile.feature.library.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.library.shelf.LibraryShelfRepository
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.settings.BasePreferences
import com.novelrealm.mobile.core.preference.store.Preference
import com.novelrealm.mobile.core.preference.store.getAndSet
import com.novelrealm.mobile.core.preference.store.toggle
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.library.pipeline.LibraryPipeline
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The sheet of the library: its filters, the order of the category shown, and the display of its pages. */
class LibrarySettingsViewModel(
    private val shelfRepository: LibraryShelfRepository,
    private val libraryPreferences: LibraryPreferences,
    basePreferences: BasePreferences,
) : ViewModel() {

    private val pipeline = LibraryPipeline(shelfRepository, libraryPreferences, basePreferences)

    // The sheet opens on the preferences as they stand, as Mihon's does, not on defaults that change a frame later
    val uiState: StateFlow<LibrarySettingsUiState> = combine(pipeline.itemPreferences(), pipeline.display(),
        ::LibrarySettingsUiState).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds),
        LibrarySettingsUiState(pipeline.currentItemPreferences(), pipeline.currentDisplay()))

    fun onAction(action: LibrarySettingsAction) {
        when (action) {
            is LibrarySettingsAction.ToggleFilter -> filterOf(action.filter).getAndSet { it.next() }
            is LibrarySettingsAction.SetSort -> viewModelScope.launch {
                shelfRepository.setSort(action.categoryId, action.type, action.direction)
            }
            is LibrarySettingsAction.SetDisplayMode -> libraryPreferences.displayMode.set(action.mode)
            is LibrarySettingsAction.SetColumns -> {
                val columns = if (action.landscape) libraryPreferences.landscapeColumns
                    else libraryPreferences.portraitColumns

                columns.set(action.columns)
            }
            is LibrarySettingsAction.Toggle -> optionOf(action.option).toggle()
        }
    }

    private fun filterOf(filter: LibraryFilter): Preference<TriStateFilter> = when (filter) {
        LibraryFilter.Downloaded -> libraryPreferences.filterDownloaded
        LibraryFilter.Unread -> libraryPreferences.filterUnread
        LibraryFilter.Started -> libraryPreferences.filterStarted
        LibraryFilter.Bookmarked -> libraryPreferences.filterBookmarked
        LibraryFilter.Completed -> libraryPreferences.filterCompleted
        LibraryFilter.IntervalCustom -> libraryPreferences.filterIntervalCustom
    }

    private fun optionOf(option: LibraryDisplayOption): Preference<Boolean> = when (option) {
        LibraryDisplayOption.DownloadBadge -> libraryPreferences.downloadBadge
        LibraryDisplayOption.UnreadBadge -> libraryPreferences.unreadBadge
        LibraryDisplayOption.LanguageBadge -> libraryPreferences.languageBadge
        LibraryDisplayOption.ContinueButton -> libraryPreferences.showContinueReadingButton
        LibraryDisplayOption.CategoryTabs -> libraryPreferences.categoryTabs
        LibraryDisplayOption.CategoryCount -> libraryPreferences.categoryNumberOfItems
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                LibrarySettingsViewModel(container.library.shelfRepository, container.libraryPreferences,
                    container.basePreferences)
            }
        }
    }
}
