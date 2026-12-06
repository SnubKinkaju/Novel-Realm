package com.novelrealm.mobile.feature.updates.rows

import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.core.ui.download.ChapterDownloadPhase
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatesItemsTest {

    private fun update(id: Long, at: String) = UpdateEntryResponse(chapterId = id, chapterNumber = id.toInt(),
        chapterTitle = "", novelId = 1L, novelTitle = "Roman", novelCoverImageUrl = null, read = false,
        bookmarked = false, scrollPosition = 0, publishedAt = at)

    @Test
    fun eachDayHeadsItsUpdatesWhichCarryTheirDownloadAndSelection() {
        val entries = listOf(update(3L, "2026-12-05T22:00:00Z"), update(2L, "2026-12-05T08:00:00Z"),
            update(1L, "2026-12-04T23:30:00Z"))
        val downloading = ChapterDownloadIndication(ChapterDownloadPhase.DOWNLOADING, 40)
        val idle = ChapterDownloadIndication(ChapterDownloadPhase.NOT_DOWNLOADED)
        val input = UpdatesItemsInput(entries, setOf(2L)) { if (it.chapterId == 3L) downloading else idle }

        val items = updatesItems(input, ZoneOffset.UTC)

        assertEquals(listOf(
            UpdatesItem.Day(LocalDate.of(2026, 12, 5), "2026-12-05T22:00:00Z"),
            UpdatesItem.Update(entries[0], downloading, selected = false),
            UpdatesItem.Update(entries[1], idle, selected = true),
            UpdatesItem.Day(LocalDate.of(2026, 12, 4), "2026-12-04T23:30:00Z"),
            UpdatesItem.Update(entries[2], idle, selected = false),
        ), items)
    }

    @Test
    fun theDaysFollowTheZoneOfTheDevice() {
        val entries = listOf(update(2L, "2026-12-05T08:00:00Z"), update(1L, "2026-12-04T23:30:00Z"))
        val input = UpdatesItemsInput(entries, emptySet()) {
            ChapterDownloadIndication(ChapterDownloadPhase.NOT_DOWNLOADED)
        }

        val days = updatesItems(input, ZoneOffset.ofHours(2)).filterIsInstance<UpdatesItem.Day>()

        assertEquals(listOf(LocalDate.of(2026, 12, 5)), days.map { it.date })
    }
}
