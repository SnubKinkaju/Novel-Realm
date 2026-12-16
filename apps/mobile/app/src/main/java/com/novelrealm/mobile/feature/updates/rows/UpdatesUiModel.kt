// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, UpdatesItem of app/src/main/java/eu/kanade/tachiyomi/ui/updates/
// UpdatesViewModel.kt, UpdatesUiModel of app/src/main/java/eu/kanade/presentation/updates/UpdatesScreen.kt and the
// separators of the state's getUiModel.
// Modified for Novel Realm: the download state a value of the item; the separators built once per state, off the
// composition, in one pass; a header keeps the first update of its day, which its label is read from.
package com.novelrealm.mobile.feature.updates.rows

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.updates.UpdatesWithRelations
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

@Immutable
data class UpdatesItem(
    val update: UpdatesWithRelations,
    val selected: Boolean = false,
    /** Where the chapter stands in the downloads; null when it is neither queued nor downloaded. */
    val downloadState: Download.State? = null,
)

@Immutable
sealed interface UpdatesUiModel {
    val key: String

    /** The day the chapters under it were found; [dateFetch] is the first of them. */
    data class Header(val date: LocalDate, val dateFetch: Instant) : UpdatesUiModel {
        override val key: String get() = "updatesHeader-$date"
    }

    data class Item(val item: UpdatesItem) : UpdatesUiModel {
        override val key: String get() = "updates-${item.update.novelId}-${item.update.chapterId}"
    }
}

/** The updates, newest first, under a header at each change of day in [zone]. */
fun List<UpdatesItem>.toUpdatesUiModels(zone: ZoneId): List<UpdatesUiModel> = buildList {
    var day: LocalDate? = null

    this@toUpdatesUiModels.forEach { item ->
        val fetched = item.update.dateFetch
        val date = java.time.Instant.ofEpochMilli(fetched.toEpochMilliseconds()).atZone(zone).toLocalDate()

        if (date != day) add(UpdatesUiModel.Header(date, fetched))
        day = date
        add(UpdatesUiModel.Item(item))
    }
}
