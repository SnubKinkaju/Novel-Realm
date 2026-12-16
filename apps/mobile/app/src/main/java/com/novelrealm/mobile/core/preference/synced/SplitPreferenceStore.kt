package com.novelrealm.mobile.core.preference.synced

import com.novelrealm.mobile.core.preference.store.Preference
import com.novelrealm.mobile.core.preference.store.PreferenceStore

/**
 * The one store the preference classes read: the keys of [SyncedPreferenceKey] from [synced], every other key from
 * [device]. The sync replaces [synced] with the store of the open profile, kept in its `synced_preference` table with
 * a stamp per key; until then both are the device's file.
 *
 * Whatever store [synced] is, the theme is among its keys and the first frame reads it: that store serves its values
 * from memory, loaded off the main thread before the activity draws.
 */
class SplitPreferenceStore(
    private val device: PreferenceStore,
    private val synced: PreferenceStore,
) : PreferenceStore {

    private fun storeOf(key: String): PreferenceStore = if (key in SyncedPreferenceKey.keys) synced else device

    override fun getString(key: String, defaultValue: String): Preference<String> =
        storeOf(key).getString(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Preference<Long> = storeOf(key).getLong(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Preference<Int> = storeOf(key).getInt(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        storeOf(key).getFloat(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        storeOf(key).getBoolean(key, defaultValue)

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        storeOf(key).getStringSet(key, defaultValue)

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = storeOf(key).getObjectFromString(key, defaultValue, serializer, deserializer)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> = storeOf(key).getObjectFromInt(key, defaultValue, serializer, deserializer)

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> = storeOf(key).getObjectSetFromStringSet(key, defaultValue, serializer, deserializer)

    // Only the allow-listed keys of the synced store, so that a store shared by both sides lists each key once.
    override fun getAll(): Map<String, *> =
        device.getAll().filterKeys { it !in SyncedPreferenceKey.keys } +
            synced.getAll().filterKeys { it in SyncedPreferenceKey.keys }
}
