package com.novelrealm.mobile.core.data.syncpreference

import com.novelrealm.mobile.core.data.sync.SyncedPreferenceRepository
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.profile.ProfileDatabase
import com.novelrealm.mobile.core.preference.store.Preference
import com.novelrealm.mobile.core.preference.store.PreferenceStore
import com.novelrealm.mobile.core.preference.synced.SyncedPreferenceKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The store of the synced preferences (decision D10) over the profile's `synced_preference` table. The values are
 * served from [device], in memory, so that the first frame reads the theme at once: a change the member makes goes
 * there and, stamped, into the profile's table for the sync; a value the sync brought from another device goes from
 * the table into [device]. A device value is never deleted: a profile that holds no value of a key leaves it as is.
 */
class ProfilePreferenceStore(
    private val device: PreferenceStore,
    handler: DatabaseHandler,
    scope: CoroutineScope,
) : PreferenceStore {

    /** The way between [device] and the profile's table, both ways. */
    val mirror = PreferenceMirror(device, handler, scope)

    private val record: (String) -> Unit = mirror::record

    override fun getString(key: String, defaultValue: String): Preference<String> =
        stamped(device.getString(key, defaultValue))

    override fun getLong(key: String, defaultValue: Long): Preference<Long> = stamped(device.getLong(key, defaultValue))

    override fun getInt(key: String, defaultValue: Int): Preference<Int> = stamped(device.getInt(key, defaultValue))

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        stamped(device.getFloat(key, defaultValue))

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        stamped(device.getBoolean(key, defaultValue))

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        stamped(device.getStringSet(key, defaultValue))

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = stamped(device.getObjectFromString(key, defaultValue, serializer, deserializer))

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> = stamped(device.getObjectFromInt(key, defaultValue, serializer, deserializer))

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> = stamped(device.getObjectSetFromStringSet(key, defaultValue, serializer, deserializer))

    override fun getAll(): Map<String, *> = device.getAll()

    private fun <T> stamped(preference: Preference<T>): Preference<T> =
        if (SyncedPreferenceKey.of(preference.key()) == null) preference else Stamped(preference, record)
}

/** Carries the synced preferences between the device's store and the open profile's table. */
class PreferenceMirror(
    private val device: PreferenceStore,
    private val handler: DatabaseHandler,
    private val scope: CoroutineScope,
) {

    private val repository = SyncedPreferenceRepository(handler)

    /** Mirrors into the device's store the values each profile opened holds, as the sync changes them. */
    fun start(profiles: ProfileDatabase) {
        scope.launch {
            profiles.session.filterNotNull().collectLatest {
                handler.subscribeToList { sync_statusQueries.getPulledPreferences() }.collect { rows ->
                    rows.forEach { mirror(it.key, it.value_) }
                }
            }
        }
    }

    /** The member set [key]: its value, as the device's store keeps it, goes stamped into the profile. */
    fun record(key: String) {
        val kind = SyncedPreferenceKey.of(key)?.kind
        val value = device.getAll()[key]?.let { raw -> kind?.let { encode(it, raw) } } ?: return

        scope.launch { repository.set(key, value) }
    }

    private fun mirror(key: String, value: String) {
        val kind = SyncedPreferenceKey.of(key)?.kind ?: return
        val primitive = runCatching { Json.parseToJsonElement(value).jsonPrimitive }.getOrNull() ?: return

        when (kind) {
            SyncedPreferenceKey.Kind.BOOLEAN -> primitive.booleanOrNull?.let { device.getBoolean(key).setIfChanged(it) }
            SyncedPreferenceKey.Kind.INT -> primitive.intOrNull?.let { device.getInt(key).setIfChanged(it) }
            SyncedPreferenceKey.Kind.LONG -> primitive.longOrNull?.let { device.getLong(key).setIfChanged(it) }
            SyncedPreferenceKey.Kind.FLOAT -> primitive.floatOrNull?.let { device.getFloat(key).setIfChanged(it) }
            SyncedPreferenceKey.Kind.STRING -> primitive.takeIf { it.isString }?.content?.let {
                device.getString(key).setIfChanged(it)
            }
        }
    }
}

/** A synced preference: what the member sets is also recorded, stamped, in the profile. */
private class Stamped<T>(private val inner: Preference<T>, private val record: (String) -> Unit) :
    Preference<T> by inner {

    override fun set(value: T) {
        inner.set(value)
        record(inner.key())
    }
}

private fun <T> Preference<T>.setIfChanged(value: T) {
    if (!isSet() || get() != value) set(value)
}

/** The JSON value of a preference as the server keeps it, of the type its [kind] says. */
internal fun encode(kind: SyncedPreferenceKey.Kind, raw: Any): String? = when (kind) {
    SyncedPreferenceKey.Kind.BOOLEAN -> (raw as? Boolean)?.let(::JsonPrimitive)
    SyncedPreferenceKey.Kind.INT, SyncedPreferenceKey.Kind.LONG -> (raw as? Number)?.toLong()?.let(::JsonPrimitive)
    SyncedPreferenceKey.Kind.FLOAT -> (raw as? Number)?.toFloat()?.let(::JsonPrimitive)
    SyncedPreferenceKey.Kind.STRING -> (raw as? String)?.let(::JsonPrimitive)
}?.toString()
