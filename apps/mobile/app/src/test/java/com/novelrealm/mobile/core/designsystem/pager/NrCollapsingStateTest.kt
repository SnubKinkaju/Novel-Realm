package com.novelrealm.mobile.core.designsystem.pager

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NrCollapsingStateTest {
    private val state = NrCollapsingState().apply { range = 300f }

    @Test
    fun theHeaderCollapsesNoFurtherThanItsRangeAndAnswersWhatItUsed() {
        assertEquals(-200f, state.consume(-200f))
        assertEquals(-100f, state.consume(-250f))

        assertEquals(-300f, state.offset)
        assertTrue(state.collapsed)
        assertEquals(1f, state.fraction)
    }

    @Test
    fun aListCollapsesTheHeaderBeforeScrollingAndBringsItBackOnlyWithWhatItLeaves() {
        val connection = state.connection

        val before = connection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        val downBefore = connection.onPreScroll(Offset(0f, 50f), NestedScrollSource.UserInput)
        val after = connection.onPostScroll(Offset.Zero, Offset(0f, 80f), NestedScrollSource.UserInput)

        assertEquals(-120f, before.y)
        assertEquals(0f, downBefore.y)
        assertEquals(80f, after.y)
        assertEquals(-40f, state.offset)
        assertFalse(state.collapsed)
    }

    @Test
    fun anExpandedHeaderLeavesAPullToTheScreenAbove() {
        val left = state.connection.onPostScroll(Offset.Zero, Offset(0f, 60f), NestedScrollSource.UserInput)

        assertEquals(0f, left.y)
        assertEquals(0f, state.offset)
    }
}
