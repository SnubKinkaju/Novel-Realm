package com.novelrealm.mobile.feature.novel.chapters

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterRowTest {

    @Test
    fun aChapterShowsTheDayItsSourcePublishedItRatherThanTheDayTheServerLearntOfIt() {
        val reported = chapterResponse(1, 2, 1).copy(createdAt = "2026-12-15T01:00:00Z",
            publishedAt = "2026-12-09T08:00:00Z")

        assertEquals("2026-12-09T08:00:00Z", reported.shownDate)
    }

    @Test
    fun aChapterWhoseSourceGivesNoDateShowsTheDayTheServerLearntOfIt() {
        assertEquals("2026-01-01T00:00:00Z", chapterResponse(1, 2, 1).shownDate)
    }
}
