package com.novelrealm.mobile.core.data.catalog

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class CatalogDisplayStore internal constructor(private val storage: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("catalogue-display", Context.MODE_PRIVATE))

    fun read(): String? = storage.getString("layout", null)

    fun write(value: String) {
        storage.edit { putString("layout", value) }
    }
}
