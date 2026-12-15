package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test

class ChapterListSectionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun dayLabel(day: Instant, clock: Clock) = relativeDayLabel(day.toString(), clock).resolve(context)

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mountedListUpdatesAtLocalMidnightAndWhenTheZoneChanges() {
        val before = Instant.parse("2026-03-12T22:59:59Z")
        val zone = ZoneOffset.ofHours(1)
        val day = mutableStateOf(LocalDay.from(Clock.fixed(before, zone)))
        val chapter = ChapterResponse(chapterNumber = 1, createdAt = before.toString(), id = 1, novelId = 1,
            title = "La vigie", editionId = 1, address = null, publishedAt = null)
        val row = ChapterRowUiState(chapter, null, bookmarked = false, selected = false)
        val summary = ChapterListSummary(1, 1, filtered = false, ascending = true, failed = false)
        compose.setContent {
            NovelRealmTheme {
                val content = ChapterListContent(listOf(chapter), summary, day.value) { _, label ->
                    row.copy(dateLabel = label)
                }

                LazyColumn { chapterListSection(content) {} }
            }
        }

        compose.onNodeWithText(dayLabel(before, Clock.fixed(before, zone))).assertExists()

        val after = before.plusSeconds(1)
        compose.runOnIdle { day.value = LocalDay.from(Clock.fixed(after, zone)) }
        compose.onNodeWithText(dayLabel(before, Clock.fixed(after, zone))).assertExists()
        compose.runOnIdle { day.value = LocalDay.from(Clock.fixed(after, ZoneOffset.UTC)) }
        compose.onNodeWithText(dayLabel(before, Clock.fixed(after, ZoneOffset.UTC))).assertExists()
    }
}
