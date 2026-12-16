package com.novelrealm.mobile.core.data.libraryupdate.notify

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.core.data.libraryupdate.run.UpdatedNovel
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val ICON_SIZE = 192

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class NewChapterNotificationsTest {

    @Test
    fun eachNovelRingsWithItsCoverAtAHighPriority() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val icon = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
        val notifications = NewChapterNotifications(context, NotificationManagerCompat.from(context)) { icon }
        val novel = networkNovel().copy(id = 7)

        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.show(listOf(UpdatedNovel(novel, listOf(networkChapter(novel.id, 1).copy(id = 70)))), "local")

        val posted = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .allNotifications
        val ofTheNovel = posted.single { it.extras.getCharSequence(NotificationCompat.EXTRA_TITLE) == novel.title }

        // Mihon rings with the priority of the notification, which a channel replaces from Android 8 on.
        @Suppress("DEPRECATION")
        val priorities = posted.map { it.priority }

        assertEquals(2, posted.size)
        assertNotNull(ofTheNovel.getLargeIcon())
        assertEquals(listOf(NotificationCompat.PRIORITY_HIGH, NotificationCompat.PRIORITY_HIGH), priorities)
    }
}
