package com.novelrealm.mobile.core.data.link

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The notification of an expedited run of the link lane, where Android runs it as a foreground service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class LinkLaneNoticeTest {

    @Test
    fun theForegroundNoticeOfTheLaneIsSilentOnItsOwnChannel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = linkLaneForeground(context)
        val channel = NotificationManagerCompat.from(context).getNotificationChannelCompat(LINK_LANE_CHANNEL)

        assertEquals(LINK_LANE_CHANNEL, info.notification.channelId)
        assertEquals(NotificationManagerCompat.IMPORTANCE_LOW, channel?.importance)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, info.foregroundServiceType)
    }
}
