package com.novelrealm.mobile.feature.reader.session

import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val OPENED = ChapterPosition(block = 4, blockOffset = 2_000)
private val PULLED = ChapterPosition(block = 9, blockOffset = 500)

class ReaderPositionTrackerTest {

    private val position = ReaderPositionTracker().apply { opened(OPENED) }

    @Test
    fun aPositionAnotherDeviceWroteMovesThePageTheMemberHasNotMoved() {
        assertTrue(position.pull(PULLED, read = false))
        assertEquals(PULLED, position.last)
    }

    @Test
    fun aPulledPositionLeavesAReadChapterOrTheSamePositionAlone() {
        assertFalse(position.pull(PULLED, read = true))
        assertFalse(position.pull(OPENED, read = false))
        assertEquals(OPENED, position.last)
    }

    @Test
    fun thePageSettlingNearWhereItWasMovedIsNotTheMembersMove() {
        position.pull(PULLED, read = false)

        assertFalse(position.settled(ChapterPosition(block = 9, blockOffset = 580), finishing = false))
        assertTrue(position.pull(OPENED, read = false))
    }

    @Test
    fun theMemberMovingThePageKeepsAPulledPositionAway() {
        assertTrue(position.settled(ChapterPosition(block = 5, blockOffset = 0), finishing = false))
        assertFalse(position.pull(PULLED, read = false))
        assertEquals(ChapterPosition(block = 5, blockOffset = 0), position.last)
    }

    @Test
    fun finishingIsTheMembersMoveEvenWhereThePageStands() {
        assertTrue(position.settled(OPENED, finishing = true))
    }

    @Test
    fun openingAChapterForgetsThatTheMemberMoved() {
        position.settled(ChapterPosition(block = 5, blockOffset = 0), finishing = false)
        position.opened(OPENED)

        assertTrue(position.pull(PULLED, read = false))
    }
}
