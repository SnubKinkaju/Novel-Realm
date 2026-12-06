package com.novelrealm.mobile.feature.member.rows

import com.novelrealm.mobile.core.network.ApiResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeoplePageTest {

    private val shown = PeoplePage(rows = listOf(1L, 2L), cursor = "next", loaded = true)

    @Test
    fun onlyALaterPageUnderShownRowsIsAppending() {
        assertTrue(shown.started(first = false).appending)
        assertFalse(shown.started(first = true).appending)
        assertFalse(PeoplePage<Long>().started(first = false).appending)
    }

    @Test
    fun theAnswerOfALaterPageEndsTheAppending() {
        val appending = shown.started(first = false)

        assertFalse(appending.arrived(listOf(3L), null, first = false) { it }.appending)
        assertFalse(appending.failed(ApiResult.Error(500, "down"), first = false).appending)
        assertTrue(appending.failed(ApiResult.Error(500, "down"), first = false).pageError)
    }
}
