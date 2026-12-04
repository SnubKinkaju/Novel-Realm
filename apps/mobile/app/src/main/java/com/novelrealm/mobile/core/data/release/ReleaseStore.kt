package com.novelrealm.mobile.core.data.release

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

private const val FILE_NAME = "novelrealm_release"
private const val KEY_DISMISSED_VERSION = "dismissed_version"

/**
 * The release whose update the user put off with "Plus tard", kept on the device: the app does not offer that release
 * again, and offers the next one.
 */
class ReleaseStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    fun dismissedVersion(): String? = storage.getString(KEY_DISMISSED_VERSION, null)

    fun dismiss(version: String) = storage.edit { putString(KEY_DISMISSED_VERSION, version) }
}
