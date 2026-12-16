package com.novelrealm.mobile.core.data.syncschedule

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether an activity of the app is on the screen, told by Android on the main thread and read off it: the sync pulls
 * on the way in when its last pull is old and pushes on the way out, and the bell asks its count once per [entries].
 * A change of configuration, which stops an activity to start it again, is no way out.
 */
class AppForeground : Application.ActivityLifecycleCallbacks {

    private var started = 0
    private val entered = MutableStateFlow(0)
    private val visible = MutableStateFlow(false)

    /** How many times the app came to the foreground since it started. */
    val entries: StateFlow<Int> = entered.asStateFlow()

    val shown: StateFlow<Boolean> = visible.asStateFlow()

    override fun onActivityStarted(activity: Activity) {
        started++

        if (visible.value) return

        visible.value = true
        entered.value++
    }

    override fun onActivityStopped(activity: Activity) {
        started = (started - 1).coerceAtLeast(0)

        if (started == 0 && !activity.isChangingConfigurations) visible.value = false
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
