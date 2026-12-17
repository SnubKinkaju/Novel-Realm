// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the State of app/src/main/java/eu/kanade/tachiyomi/ui/updates/
// UpdatesViewModel.kt.
// Modified for Novel Realm: the rows with their headers built with the state; the time of the last library update and
// the filter sheet in the state; no delete confirmation until the downloads are ported.
package com.novelrealm.mobile.feature.updates.overview

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.ui.noticequeue.RefreshFeedback
import com.novelrealm.mobile.core.data.libraryupdate.run.ManualUpdate
import com.novelrealm.mobile.feature.updates.rows.UpdatesItem
import com.novelrealm.mobile.feature.updates.rows.UpdatesUiModel

@Immutable
data class UpdatesUiState(
    val isLoading: Boolean = true,
    val refresh: RefreshFeedback = RefreshFeedback(),
    val hasActiveFilters: Boolean = false,
    val items: List<UpdatesItem> = emptyList(),
    /** [items] under the header of their day, as the list draws them. */
    val uiModels: List<UpdatesUiModel> = emptyList(),
    /** When the library was last updated, in epoch milliseconds; 0 if never. */
    val lastUpdated: Long = 0,
    val filterOpen: Boolean = false,
    val manualReport: ManualUpdate? = null,
) {
    val selected: List<UpdatesItem> = items.filter { it.selected }
    val selectionMode: Boolean = items.any { it.selected }
}
