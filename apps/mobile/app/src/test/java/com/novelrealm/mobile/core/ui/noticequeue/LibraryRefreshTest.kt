package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRefreshTest {
    @Test
    fun aMenuRequestAcknowledgesTheScopeWithoutPullAnimation() = runTest {
        val requested = mutableListOf<Long?>()
        val refresh = LibraryRefresh(this) { requested.add(it) }

        refresh.start(null, fromPull = false)
        runCurrent()

        val global = refresh.state.value

        assertEquals(UiText.Resource(R.string.library_updating_library_message), global.notice?.message)
        assertFalse(global.pulling)

        refresh.start(2L, fromPull = false)
        runCurrent()
        refresh.dismiss(requireNotNull(global.notice).id)

        assertEquals(listOf(null, 2L), requested)
        assertEquals(UiText.Resource(R.string.library_updating_category_message), refresh.state.value.notice?.message)
        assertFalse(refresh.state.value.pulling)
    }

    @Test
    fun anAlreadyRunningUpdateHasItsOwnMessageAndDoesNotRestartTheSpinner() = runTest {
        val refresh = LibraryRefresh(this) { false }

        refresh.start(2L, fromPull = true)
        runCurrent()

        val feedback = refresh.state.value

        assertEquals(UiText.Resource(R.string.library_update_running_message), feedback.notice?.message)
        assertFalse(feedback.pulling)

        refresh.dismiss(requireNotNull(feedback.notice).id)
        assertEquals(RefreshFeedback(), refresh.state.value)
    }

    @Test
    fun aStartedPullShowsTheSpinnerForOneSecondIndependentlyOfTheCheckResults() = runTest {
        val refresh = LibraryRefresh(this) { true }

        refresh.start(0L, fromPull = true)
        runCurrent()

        val notice = refresh.state.value.notice

        assertEquals(UiText.Resource(R.string.library_updating_category_message), notice?.message)
        assertTrue(refresh.state.value.pulling)

        advanceTimeBy(1_000L)
        runCurrent()

        assertFalse(refresh.state.value.pulling)
        assertEquals(notice, refresh.state.value.notice)
    }
}
