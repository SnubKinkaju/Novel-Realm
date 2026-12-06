package com.novelrealm.mobile.core.data.publication

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** The tab of the Fil last shown on this device, which the Fil opens on at its next start; null before the first. */
class FeedTabStore internal constructor(private val storage: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("feed", Context.MODE_PRIVATE))

    fun read(): String? = storage.getString(KEY, null)

    fun write(tab: String) {
        if (read() != tab) storage.edit { putString(KEY, tab) }
    }

    private companion object {
        const val KEY = "feed_tab"
    }
}
