// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the State and Dialog of
// app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryViewModel.kt.
// Modified for Novel Realm: the chapter to open and the messages are fields of the state rather than events; the
// heart opens its own panel; a failed read of the list is a field of the state rather than a message.
package com.novelrealm.mobile.feature.history.overview

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.history.HistoryWithRelations
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.feature.history.rows.HistoryUiModel

@Immutable
data class HistoryUiState(
    val searchQuery: String? = null,
    /** Null while the first list loads. */
    val list: List<HistoryUiModel>? = null,
    /** Whether the read of the list for the current search failed, which the screen shows in place of the list. */
    val loadFailed: Boolean = false,
    val dialog: HistoryDialog? = null,
    /** The chapter the screen opens, once the next chapter of a tapped reading is found. */
    val openChapterId: Long? = null,
    val notices: List<NrNotice> = emptyList(),
)

@Immutable
sealed interface HistoryDialog {
    data object DeleteAll : HistoryDialog
    data class Delete(val history: HistoryWithRelations) : HistoryDialog

    /** Adding the novel to the library, which may ask for its categories or about a duplicate. */
    data class Favorite(val novelId: Long) : HistoryDialog
}
