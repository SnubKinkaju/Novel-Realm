package com.novelrealm.mobile.core.data.libraryupdate.progress

import android.app.Application
import android.app.Notification
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.R
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class ProgressNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val renderer = ProgressNotification(context)
    private val current = ProgressSnapshot(listOf("Winter", "Evening"), 2, 4)

    @Test
    fun theCollapsedViewShowsTheCountAndFirstNovelAndExpandingListsEveryActiveNovel() {
        val notice = renderer.build(current, hideTitles = false)
        val compact = notice.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        val expanded = notice.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()

        assertTrue(compact.contains("2/4"))
        assertTrue(compact.contains("50"))
        assertTrue(compact.contains("Winter"))
        assertTrue(expanded.contains("Winter\nEvening"))
        assertEquals(2, notice.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(4, notice.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(1, notice.actions.size)
        assertCountsOnly(requireNotNull(notice.publicVersion))
    }

    @Test
    fun hidingTitlesLeavesTheCountAndCancelActionAvailable() {
        val notice = renderer.build(current, hideTitles = true)

        assertCountsOnly(notice)
        assertEquals(1, notice.actions.size)
    }

    private fun assertCountsOnly(notice: Notification) {
        val compact = notice.extras.getCharSequence(Notification.EXTRA_TITLE).toString()

        assertTrue(compact.contains("2/4"))
        assertTrue(compact.contains("50"))
        assertFalse(compact.contains("Winter"))
        assertFalse(compact.contains("Evening"))
        assertEquals(context.getString(R.string.library_updating_library_message),
            notice.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertNull(notice.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
    }
}
