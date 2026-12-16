package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.history.HistoryWithRelations
import com.novelrealm.mobile.core.data.novel.NovelCover
import com.novelrealm.mobile.feature.history.rows.toHistoryUiModels
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.time.ZoneId
import kotlin.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val READINGS = listOf(
    reading(1, "Les Brumes de Lanterne-Haute", "2025-03-02T19:45:00Z").copy(chapterNumber = 12.0),
    reading(2, "Tidewater Tales", "2025-03-02T08:10:00Z").run {
        copy(chapterNumber = 3.5, coverData = coverData.copy(isNovelFavorite = false))
    },
    reading(3, "Une très longue histoire dont le titre ne tient pas sur deux lignes de la liste",
        "2025-02-27T21:00:00Z").copy(chapterNumber = 140.0),
)

private fun reading(id: Long, title: String, readAt: String) = HistoryWithRelations(id = id, chapterId = id * 10,
    novelId = id, title = title, chapterNumber = 1.0, readAt = Instant.parse(readAt), readDuration = 0,
    coverData = NovelCover(id, sourceId = 1, isNovelFavorite = true, url = null, lastModified = null))

/** History as Mihon draws it: the readings under the header of their day, each with its heart and its removal. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class HistoryScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun theReadingsStandUnderTheirDayNewestFirst() {
        val rows = READINGS.toHistoryUiModels(ZoneId.of("Europe/Paris"))

        screenshots.capture("history-list") { HistoryContent(HistoryUiState(list = rows), {}) }
    }

    @Test
    fun anEmptyHistorySaysNothingWasReadRecently() {
        screenshots.capture("history-empty") { HistoryContent(HistoryUiState(list = emptyList()), {}) }
    }

    @Test
    fun theRemovalOfAReadingOffersToResetTheWholeNovel() {
        screenshots.captureDialog("history-remove-dialog") { HistoryDeleteDialog({}, {}) }
    }
}
