// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88,
// core/common/src/main/kotlin/tachiyomi/core/common/preference/AndroidPreference.kt.
// Modified for Novel Realm: the package, the log through android.util.Log, and a value that fails to decode read as
// the default through runCatching rather than a catch of every exception.
package com.novelrealm.mobile.core.preference.store

import android.content.SharedPreferences
import android.content.SharedPreferences.Editor
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

private const val LOG_TAG = "Preferences"

/**
 * A preference kept in [SharedPreferences]. [keyFlow] carries the keys that change in the file, null when it is
 * cleared, so that [changes] reads the value again only for its own key.
 */
sealed class AndroidPreference<T>(
    private val preferences: SharedPreferences,
    private val keyFlow: Flow<String?>,
    private val key: String,
    private val defaultValue: T,
) : Preference<T> {

    abstract fun read(preferences: SharedPreferences, key: String, defaultValue: T): T

    abstract fun write(key: String, value: T): Editor.() -> Unit

    override fun key(): String = key

    // A value of another type under the key, written by an older version, gives way to the default.
    override fun get(): T = try {
        read(preferences, key, defaultValue)
    } catch (e: ClassCastException) {
        Log.w(LOG_TAG, "Invalid value for $key; deleting", e)
        delete()
        defaultValue
    }

    override fun set(value: T) {
        preferences.edit(action = write(key, value))
    }

    override fun isSet(): Boolean = preferences.contains(key)

    override fun delete() {
        preferences.edit { remove(key) }
    }

    override fun defaultValue(): T = defaultValue

    override fun changes(): Flow<T> = keyFlow
        .filter { it == key || it == null }
        .onStart { emit(IGNITION) }
        .map { get() }
        .conflate()

    override fun stateIn(scope: CoroutineScope): StateFlow<T> = changes().stateIn(scope, SharingStarted.Eagerly, get())

    class StringPrimitive(preferences: SharedPreferences, keyFlow: Flow<String?>, key: String, defaultValue: String) :
        AndroidPreference<String>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: String): String =
            preferences.getString(key, defaultValue) ?: defaultValue

        override fun write(key: String, value: String): Editor.() -> Unit = { putString(key, value) }
    }

    class LongPrimitive(preferences: SharedPreferences, keyFlow: Flow<String?>, key: String, defaultValue: Long) :
        AndroidPreference<Long>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Long): Long =
            preferences.getLong(key, defaultValue)

        override fun write(key: String, value: Long): Editor.() -> Unit = { putLong(key, value) }
    }

    class IntPrimitive(preferences: SharedPreferences, keyFlow: Flow<String?>, key: String, defaultValue: Int) :
        AndroidPreference<Int>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Int): Int =
            preferences.getInt(key, defaultValue)

        override fun write(key: String, value: Int): Editor.() -> Unit = { putInt(key, value) }
    }

    class FloatPrimitive(preferences: SharedPreferences, keyFlow: Flow<String?>, key: String, defaultValue: Float) :
        AndroidPreference<Float>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Float): Float =
            preferences.getFloat(key, defaultValue)

        override fun write(key: String, value: Float): Editor.() -> Unit = { putFloat(key, value) }
    }

    class BooleanPrimitive(preferences: SharedPreferences, keyFlow: Flow<String?>, key: String, defaultValue: Boolean) :
        AndroidPreference<Boolean>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Boolean): Boolean =
            preferences.getBoolean(key, defaultValue)

        override fun write(key: String, value: Boolean): Editor.() -> Unit = { putBoolean(key, value) }
    }

    class StringSetPrimitive(
        preferences: SharedPreferences,
        keyFlow: Flow<String?>,
        key: String,
        defaultValue: Set<String>,
    ) : AndroidPreference<Set<String>>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Set<String>): Set<String> =
            preferences.getStringSet(key, defaultValue) ?: defaultValue

        override fun write(key: String, value: Set<String>): Editor.() -> Unit = { putStringSet(key, value) }
    }

    class ObjectAsString<T>(
        preferences: SharedPreferences,
        keyFlow: Flow<String?>,
        key: String,
        defaultValue: T,
        private val serializer: (T) -> String,
        private val deserializer: (String) -> T,
    ) : AndroidPreference<T>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: T): T =
            runCatching { preferences.getString(key, null)?.let(deserializer) }.getOrNull() ?: defaultValue

        override fun write(key: String, value: T): Editor.() -> Unit = { putString(key, serializer(value)) }
    }

    class ObjectAsInt<T>(
        preferences: SharedPreferences,
        keyFlow: Flow<String?>,
        key: String,
        defaultValue: T,
        private val serializer: (T) -> Int,
        private val deserializer: (Int) -> T,
    ) : AndroidPreference<T>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: T): T = runCatching {
            if (preferences.contains(key)) deserializer(preferences.getInt(key, 0)) else defaultValue
        }.getOrDefault(defaultValue)

        override fun write(key: String, value: T): Editor.() -> Unit = { putInt(key, serializer(value)) }
    }

    class ObjectSetAsStringSet<T>(
        preferences: SharedPreferences,
        keyFlow: Flow<String?>,
        key: String,
        defaultValue: Set<T>,
        private val serializer: (T) -> String,
        private val deserializer: (String) -> T?,
    ) : AndroidPreference<Set<T>>(preferences, keyFlow, key, defaultValue) {

        override fun read(preferences: SharedPreferences, key: String, defaultValue: Set<T>): Set<T> =
            runCatching { preferences.getStringSet(key, null)?.mapNotNull(deserializer)?.toSet() }.getOrNull()
                ?: defaultValue

        override fun write(key: String, value: Set<T>): Editor.() -> Unit =
            { putStringSet(key, value.map(serializer).toSet()) }
    }

    private companion object {
        const val IGNITION = "ignition"
    }
}
