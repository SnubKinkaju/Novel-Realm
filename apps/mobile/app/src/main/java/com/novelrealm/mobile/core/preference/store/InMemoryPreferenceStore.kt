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
// core/common/src/main/kotlin/tachiyomi/core/common/preference/InMemoryPreferenceStore.kt.
// Modified for Novel Realm: a key asked twice gives the same preference, so that two holders of one key see each
// other's writes as they do over a file.
package com.novelrealm.mobile.core.preference.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Preferences held in memory, for the tests and the previews. [initialPreferences] are set from the start. */
class InMemoryPreferenceStore(
    initialPreferences: Sequence<InMemoryPreference<*>> = emptySequence(),
) : PreferenceStore {

    private val preferences: MutableMap<String, InMemoryPreference<*>> =
        initialPreferences.associateByTo(mutableMapOf()) { it.key() }

    override fun getString(key: String, defaultValue: String): Preference<String> = preference(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Preference<Long> = preference(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Preference<Int> = preference(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> = preference(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> = preference(key, defaultValue)

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        preference(key, defaultValue)

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = preference(key, defaultValue)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> = preference(key, defaultValue)

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> = preference(key, defaultValue)

    override fun getAll(): Map<String, *> =
        preferences.filterValues { it.isSet() }.mapValues { (_, preference) -> preference.get() }

    // Mihon's cast of the value held under the key: a key always names one type, as over a file.
    @Suppress("UNCHECKED_CAST")
    private fun <T> preference(key: String, defaultValue: T): Preference<T> {
        val held = preferences[key]

        if (held != null && held.defaultValue() == defaultValue) return held as Preference<T>

        val data = held?.takeIf { it.isSet() }?.get() as T?

        return InMemoryPreference(key, data, defaultValue).also { preferences[key] = it }
    }

    class InMemoryPreference<T>(private val key: String, initialData: T?, private val defaultValue: T) :
        Preference<T> {

        private val data = MutableStateFlow(initialData)

        override fun key(): String = key

        override fun get(): T = data.value ?: defaultValue

        override fun isSet(): Boolean = data.value != null

        override fun delete() {
            data.value = null
        }

        override fun defaultValue(): T = defaultValue

        override fun changes(): Flow<T> = data.map { it ?: defaultValue }

        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            changes().stateIn(scope, SharingStarted.Eagerly, get())

        override fun set(value: T) {
            data.value = value
        }
    }
}
