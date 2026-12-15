package com.novelrealm.mobile.app.libraryupdate

import android.content.Context
import android.content.Intent
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class LibraryUpdateActionReceiverTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun eachButtonCarriesItsNovelAndChaptersToTheReceiver() {
        val markRead = shadowOf(LibraryUpdateActionReceiver.markRead(context, 4, listOf(41, 42))).savedIntent
        val download = shadowOf(LibraryUpdateActionReceiver.download(context, 4, listOf(41))).savedIntent
        val cancel = shadowOf(LibraryUpdateActionReceiver.cancel(context)).savedIntent

        val expected = listOf(LibraryUpdateAction.MarkRead(4, listOf(41, 42)),
            LibraryUpdateAction.Download(4, listOf(41)), LibraryUpdateAction.Cancel)

        assertEquals(expected, listOf(markRead, download, cancel).map(LibraryUpdateActionReceiver::actionOf))
    }

    @Test
    fun theButtonsOfTwoNovelsKeepTheirOwnChapters() {
        val first = LibraryUpdateActionReceiver.markRead(context, 4, listOf(41))
        val second = LibraryUpdateActionReceiver.markRead(context, 5, listOf(51))

        assertNotEquals(first, second)
        assertEquals(LibraryUpdateAction.MarkRead(4, listOf(41)),
            LibraryUpdateActionReceiver.actionOf(shadowOf(first).savedIntent))
    }

    @Test
    fun anIntentOfNoButtonIsIgnored() {
        assertNull(LibraryUpdateActionReceiver.actionOf(Intent("other")))
        assertNull(LibraryUpdateActionReceiver.actionOf(Intent(LibraryUpdateActionReceiver.ACTION_MARK_READ)))
    }
}
