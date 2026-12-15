package com.novelrealm.mobile.core.designsystem.hidingheader

import org.junit.Assert.assertEquals
import org.junit.Test

class NrHidingBarStateTest {
    @Test
    fun theBarLeavesByTheShareOfTheHeaderThatLeft() {
        val bar = NrHidingBarState()
        val header = NrHidingHeaderState(100f)

        val alone = bar.hidden
        bar.follow(header)
        header.follow(-40f)

        val partly = bar.hidden
        header.follow(-500f)

        val hidden = bar.hidden
        header.follow(25f)

        assertEquals(listOf(0f, 0.4f, 1f, 0.75f), listOf(alone, partly, hidden, bar.hidden))
    }

    @Test
    fun theBarComesBackWhenTheScreenItFollowsLeaves() {
        val bar = NrHidingBarState()
        val left = NrHidingHeaderState(100f)
        val shown = NrHidingHeaderState(100f)

        bar.follow(left)
        left.follow(-100f)
        bar.follow(shown)
        bar.release(left)

        val stillFollowing = bar.hidden
        shown.follow(-100f)

        val hiddenAgain = bar.hidden
        bar.release(shown)

        assertEquals(listOf(0f, 1f, 0f), listOf(stillFollowing, hiddenAgain, bar.hidden))
    }

    @Test
    fun aHeaderWithNoHeightNeverHidesTheBar() {
        val bar = NrHidingBarState()

        bar.follow(NrHidingHeaderState(0f).apply { follow(-50f) })

        assertEquals(0f, bar.hidden, 0f)
    }
}
