package com.novelrealm.mobile.app.notify.direct

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger

/** The FCM service also starts the process on a cold delivery. Only a visible activity suppresses the alert. */
internal class MessageVisibility : Application.ActivityLifecycleCallbacks {
    private val started = AtomicInteger()
    val foreground get() = started.get() > 0

    override fun onActivityStarted(activity: Activity) { started.incrementAndGet() }

    override fun onActivityStopped(activity: Activity) { started.decrementAndGet() }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
