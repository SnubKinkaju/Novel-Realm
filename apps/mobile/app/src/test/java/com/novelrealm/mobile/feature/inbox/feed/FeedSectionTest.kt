package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.mobile.core.ui.date.LocalDay
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

private val DAY = LocalDay(LocalDate.parse("2026-12-05"), ZoneOffset.ofHours(1))

class FeedSectionTest {
    @Test
    fun rowsFallIntoTodayThisWeekAndEarlierInTheLocalZone() {
        assertEquals(FeedSection.Today, feedSection("2026-12-04T23:30:00Z", DAY))
        assertEquals(FeedSection.Week, feedSection("2026-12-04T22:30:00Z", DAY))
        assertEquals(FeedSection.Week, feedSection("2026-11-29T12:00:00Z", DAY))
        assertEquals(FeedSection.Earlier, feedSection("2026-11-28T12:00:00Z", DAY))
    }

    @Test
    fun aClockBehindTheServerAndAnUnreadableDateStillFindASection() {
        assertEquals(FeedSection.Today, feedSection("2026-12-06T08:00:00Z", DAY))
        assertEquals(FeedSection.Earlier, feedSection("invalid", DAY))
    }

    @Test
    fun aRowMovedUpBySomethingNewerStillJoinsItsOwnSectionInOrder() {
        val rows = listOf("2026-11-20T12:00:00Z", "2026-12-05T08:00:00Z", "2026-12-03T08:00:00Z")

        val sections = feedSections(rows, { it }, DAY)

        assertEquals(listOf(FeedSection.Today, FeedSection.Week, FeedSection.Earlier), sections.keys.toList())
        assertEquals(listOf("2026-11-20T12:00:00Z"), sections[FeedSection.Earlier])
    }
}
