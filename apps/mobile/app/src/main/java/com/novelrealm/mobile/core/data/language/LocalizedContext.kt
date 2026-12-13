package com.novelrealm.mobile.core.data.language

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources

/**
 * The application seen in the app's language at each read, for what no activity carries: the notifications, their
 * channels and the workers. Its `applicationContext` stays the application itself, which libraries such as WorkManager
 * expect, so the code that writes text keeps this context rather than taking `applicationContext`.
 */
class LocalizedContext(base: Context) : ContextWrapper(base) {

    override fun getResources(): Resources = AppLocale.wrap(baseContext).resources
}
