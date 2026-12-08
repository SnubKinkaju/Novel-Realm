package com.novelrealm.mobile.core.data.reading

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class ChapterGestureStore internal constructor(private val storage: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("chapter-gestures", Context.MODE_PRIVATE))

    fun read(): String? = storage.getString("mode", null)

    fun write(value: String) {
        storage.edit { putString("mode", value) }
    }
}
