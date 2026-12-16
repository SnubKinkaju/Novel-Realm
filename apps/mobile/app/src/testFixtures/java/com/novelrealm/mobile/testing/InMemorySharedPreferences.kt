package com.novelrealm.mobile.testing

import android.content.SharedPreferences

/**
 * Preferences held in memory, for the tests of what the app stores on the device; edits apply at once, and the
 * listeners hear of each changed key on the thread that applied it.
 */
class InMemorySharedPreferences : SharedPreferences {

    private val values = mutableMapOf<String, Any?>()
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): Map<String, *> = values.toMap()

    override fun getString(key: String, defaultValue: String?): String? = read(key, defaultValue)

    override fun getStringSet(key: String, defaultValues: Set<String>?): Set<String>? = read(key, defaultValues)

    override fun getInt(key: String, defaultValue: Int): Int = read(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Long = read(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Float = read(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = read(key, defaultValue)

    override fun contains(key: String): Boolean = key in values

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners += listener
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners -= listener
    }

    private inline fun <reified T> read(key: String, defaultValue: T): T = values[key] as? T ?: defaultValue

    private inner class Editor : SharedPreferences.Editor {

        private val changes = mutableMapOf<String, Any?>()
        private var clearFirst = false

        override fun putString(key: String, value: String?) = change(key, value)

        override fun putStringSet(key: String, values: Set<String>?) = change(key, values)

        override fun putInt(key: String, value: Int) = change(key, value)

        override fun putLong(key: String, value: Long) = change(key, value)

        override fun putFloat(key: String, value: Float) = change(key, value)

        override fun putBoolean(key: String, value: Boolean) = change(key, value)

        override fun remove(key: String) = change(key, null)

        override fun clear(): SharedPreferences.Editor = apply { clearFirst = true }

        override fun commit(): Boolean {
            if (clearFirst) values.clear()
            changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }

            val heard = listeners.toList()
            val keys = (if (clearFirst) listOf(null) else emptyList()) + changes.keys

            keys.forEach { key -> heard.forEach { it.onSharedPreferenceChanged(this@InMemorySharedPreferences, key) } }

            return true
        }

        override fun apply() {
            commit()
        }

        private fun change(key: String, value: Any?): SharedPreferences.Editor = apply { changes[key] = value }
    }
}
