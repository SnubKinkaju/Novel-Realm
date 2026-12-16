package com.novelrealm.mobile.core.data.syncschedule

import androidx.activity.ComponentActivity
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class AppForegroundTest {

    @Test
    fun aSecondActivityAndARotationAreNoNewEntryButALeaveAndAReturnAre() {
        val foreground = AppForeground()
        val first = Robolectric.buildActivity(ComponentActivity::class.java).get()
        val second = Robolectric.buildActivity(ComponentActivity::class.java).get()

        foreground.onActivityStarted(first)
        foreground.onActivityStarted(second)
        foreground.onActivityStopped(first)

        val whileShown = foreground.entries.value to foreground.shown.value

        foreground.onActivityStopped(second)

        val left = foreground.shown.value

        foreground.onActivityStarted(first)

        assertEquals(Triple(1 to true, false, 2), Triple(whileShown, left, foreground.entries.value))
    }
}
