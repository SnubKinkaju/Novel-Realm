package com.novelrealm.mobile.feature.library.header

import com.novelrealm.mobile.core.ui.novel.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryHeaderTest {

    @Test
    fun theSummaryCountsTheFollowedNovelsInTheSingularUpToOne() {
        assertEquals("0 roman suivi", followedSummary(total = 0, activeStatus = null))
        assertEquals("1 roman suivi", followedSummary(total = 1, activeStatus = null))
        assertEquals("3 romans suivis", followedSummary(total = 3, activeStatus = null))
    }

    @Test
    fun theSummaryRecallsTheActiveFilter() {
        assertEquals("3 romans suivis · En cours", followedSummary(total = 3, activeStatus = ReadingStatus.READING))
    }
}
