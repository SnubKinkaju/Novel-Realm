// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.updates.rows

import androidx.compose.runtime.Immutable
import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.ui.date.calendarDay
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import java.time.LocalDate
import java.time.ZoneId

/**
 * A row of the updates as Mihon's UpdatesUiModel: the header of a day, or an update with everything its row draws, so
 * a download tick or a selection recomposes only the rows it changes.
 */
@Immutable
sealed interface UpdatesItem {
    val key: Any

    /** [publishedAt] is the day's first update, which the header turns into « Aujourd'hui », « Hier » or a date. */
    data class Day(val date: LocalDate?, val publishedAt: String?) : UpdatesItem {
        override val key: Any get() = "day.$date"
    }

    data class Update(val entry: UpdateEntryResponse, val download: ChapterDownloadIndication, val selected: Boolean) :
        UpdatesItem {
        override val key: Any get() = entry.chapterId
    }
}

/** What the rows are built from: the updates shown, newest first, and what each row reads beside its update. */
class UpdatesItemsInput(
    val entries: List<UpdateEntryResponse>,
    val selection: Set<Long>,
    val download: (UpdateEntryResponse) -> ChapterDownloadIndication,
)

/** The updates under a header for each day of publication, as Mihon's separators; built off the main thread. */
fun updatesItems(input: UpdatesItemsInput, zone: ZoneId): List<UpdatesItem> = buildList {
    var day: LocalDate? = null

    input.entries.forEach { entry ->
        val date = calendarDay(entry.publishedAt, zone)

        if (isEmpty() || date != day) add(UpdatesItem.Day(date, entry.publishedAt))
        day = date
        add(UpdatesItem.Update(entry, input.download(entry), entry.chapterId in input.selection))
    }
}
