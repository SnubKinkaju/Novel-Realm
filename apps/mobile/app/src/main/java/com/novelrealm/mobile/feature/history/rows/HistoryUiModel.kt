// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, HistoryUiModel of app/src/main/java/eu/kanade/presentation/history/
// HistoryScreen.kt and toHistoryUiModels of app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryViewModel.kt.
// Modified for Novel Realm: a header keeps the first reading of its day, which its label is read from; the separators
// written as one pass instead of Mihon's insertSeparators.
package com.novelrealm.mobile.feature.history.rows

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.history.HistoryWithRelations
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

@Immutable
sealed interface HistoryUiModel {
    val key: String

    /** The day of the readings under it; [readAt] is the first of them. */
    data class Header(val date: LocalDate, val readAt: Instant) : HistoryUiModel {
        override val key: String get() = "history-header-$date"
    }

    data class Item(val item: HistoryWithRelations) : HistoryUiModel {
        override val key: String get() = "history-${item.id}"
    }
}

/** The readings, newest first, under a header at each change of day in [zone], as Mihon's separators. */
fun List<HistoryWithRelations>.toHistoryUiModels(zone: ZoneId): List<HistoryUiModel> = buildList {
    var day: LocalDate? = null

    this@toHistoryUiModels.forEach { history ->
        val date = java.time.Instant.ofEpochMilli(history.readAt.toEpochMilliseconds()).atZone(zone).toLocalDate()

        if (date != day) add(HistoryUiModel.Header(date, history.readAt))
        day = date
        add(HistoryUiModel.Item(history))
    }
}
