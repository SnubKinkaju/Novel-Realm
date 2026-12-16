package com.novelrealm.mobile.feature.novel.opening

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.database.networkChapter
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOVEL_ID = 1L

/** Chapters [numbers], each with its number as its id. */
private fun chapters(vararg numbers: Int) = numbers.map { networkChapter(NOVEL_ID, it).copy(id = it.toLong()) }

/** The page's order of the newest chapter first, as the default sort draws it. */
private fun newestFirst(rows: List<Chapter>) = rows.sortedByDescending { it.id }

private fun List<Chapter>.ids() = map { it.id }.sorted()

class ListGrowthTest {

    @Test
    fun withoutAHoldEveryRowIsDrawnAsSoonAsItIsWritten() {
        val growth = ListGrowth()

        assertEquals(listOf(1L, 2L, 3L), growth.shown(ListingHold.None, chapters(3, 2, 1), ::newestFirst).ids())
    }

    @Test
    fun aRefreshDrawsOnlyTheRowsItBeganWithUntilItsEnd() {
        val growth = ListGrowth()
        val hold = ListingHold.Whole(setOf(1L, 2L))

        val during = growth.shown(hold, chapters(4, 3, 2, 1), ::newestFirst).ids()
        val after = growth.shown(ListingHold.None, chapters(4, 3, 2, 1), ::newestFirst).ids()

        assertEquals(listOf(1L, 2L) to listOf(1L, 2L, 3L, 4L), during to after)
    }

    @Test
    fun aFirstListingDrawsItsFirstPageAtOnce() {
        val growth = ListGrowth()

        growth.shown(ListingHold.Growing, emptyList(), ::newestFirst)

        assertEquals(listOf(9L, 10L), growth.shown(ListingHold.Growing, chapters(10, 9), ::newestFirst).ids())
    }

    @Test
    fun rowsBelowThoseDrawnJoinAndRowsAboveThemWaitForTheEnd() {
        val growth = ListGrowth()

        growth.shown(ListingHold.Growing, chapters(10, 9), ::newestFirst)

        // A site that gives the newest first: its next page sorts below, and joins without moving what is read
        val older = growth.shown(ListingHold.Growing, chapters(10, 9, 8, 7), ::newestFirst).ids()
        // A chapter newer than those drawn would push them down: it waits
        val newer = growth.shown(ListingHold.Growing, chapters(11, 10, 9, 8, 7), ::newestFirst).ids()
        val end = growth.shown(ListingHold.None, chapters(11, 10, 9, 8, 7), ::newestFirst).ids()

        assertEquals(listOf(7L, 8L, 9L, 10L), older)
        assertEquals(listOf(7L, 8L, 9L, 10L), newer)
        assertEquals(listOf(7L, 8L, 9L, 10L, 11L), end)
    }

    @Test
    fun aRowTheFiltersHideStaysWhileItsNeighboursJoin() {
        val growth = ListGrowth()
        val unreadOnly = { rows: List<Chapter> -> newestFirst(rows).filterNot { it.id == 9L } }

        growth.shown(ListingHold.Growing, chapters(10, 9), unreadOnly)

        assertEquals(listOf(8L, 9L, 10L), growth.shown(ListingHold.Growing, chapters(10, 9, 8), unreadOnly).ids())
    }
}
