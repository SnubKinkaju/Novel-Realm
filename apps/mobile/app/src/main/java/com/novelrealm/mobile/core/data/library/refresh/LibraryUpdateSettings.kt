// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.library.refresh

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The keys of Mihon's LibraryPreferences, so that a reader of its code finds them.
private const val FILE_NAME = "library-update-settings"
private const val KEY_INTERVAL = "pref_library_update_interval_key"
private const val KEY_DEVICE = "library_update_restriction"
private const val KEY_ENTRY = "library_update_manga_restriction"
private const val KEY_INCLUDED = "library_update_categories"
private const val KEY_EXCLUDED = "library_update_categories_exclude"
private const val KEY_METADATA = "auto_update_metadata"
private const val KEY_CHOSEN = "library_update_interval_chosen"
private const val SHELF_SEPARATOR = ":"

/** What the automatic update waits for, as Mihon's device restrictions. */
enum class DeviceRestriction(val key: String) {
    ONLY_ON_WIFI("wifi"),
    NETWORK_NOT_METERED("network_not_metered"),
    CHARGING("ac"),
}

/** The novels an update skips, as Mihon's smart update. */
enum class EntryRestriction(val key: String) {
    COMPLETED("manga_ongoing"),
    HAS_UNREAD("manga_fully_read"),
    NOT_STARTED("manga_started"),
    OUTSIDE_RELEASE_PERIOD("manga_outside_release_period"),
}

/**
 * Mihon's library update settings, kept on the device with its defaults: the automatic update off, on Wi-Fi only when
 * on, and every skip of the smart update. The shelves an update includes or excludes belong to an account, so each is
 * kept as `account:shelf`.
 */
data class LibraryUpdateSettings(
    val intervalHours: Int = 0,
    val deviceRestrictions: Set<DeviceRestriction> = setOf(DeviceRestriction.ONLY_ON_WIFI),
    val entryRestrictions: Set<EntryRestriction> = EntryRestriction.entries.toSet(),
    val includedShelves: Set<String> = emptySet(),
    val excludedShelves: Set<String> = emptySet(),
    val refreshMetadata: Boolean = false,
    /** Whether the member chose the interval on this device; until then it follows the choice the server keeps. */
    val chosen: Boolean = false,
) {
    val automatic: Boolean get() = intervalHours > 0

    fun included(account: Long): Set<Long> = shelvesOf(includedShelves, account)

    fun excluded(account: Long): Set<Long> = shelvesOf(excludedShelves, account)

    /** The shelves of [account] the update includes and excludes, those of the other accounts kept. */
    fun withShelves(account: Long, included: Set<Long>, excluded: Set<Long>): LibraryUpdateSettings = copy(
        includedShelves = includedShelves.othersThan(account) + included.map { "$account$SHELF_SEPARATOR$it" },
        excludedShelves = excludedShelves.othersThan(account) + excluded.map { "$account$SHELF_SEPARATOR$it" },
    )

    companion object {
        /** The intervals of the automatic update Mihon offers, in hours; 0 turns it off. */
        val INTERVALS = listOf(0, 12, 24, 48, 72, 168)

        /** The interval a device takes when the member turned the update on elsewhere: Mihon's « Daily ». */
        const val DAILY = 24
    }
}

class LibraryUpdateSettingsStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(read())

    val settings: StateFlow<LibraryUpdateSettings> = state.asStateFlow()

    fun update(transform: (LibraryUpdateSettings) -> LibraryUpdateSettings) {
        val next = transform(state.value)

        storage.edit {
            putInt(KEY_INTERVAL, next.intervalHours)
            putStringSet(KEY_DEVICE, next.deviceRestrictions.mapTo(HashSet()) { it.key })
            putStringSet(KEY_ENTRY, next.entryRestrictions.mapTo(HashSet()) { it.key })
            putStringSet(KEY_INCLUDED, next.includedShelves)
            putStringSet(KEY_EXCLUDED, next.excludedShelves)
            putBoolean(KEY_METADATA, next.refreshMetadata)
            putBoolean(KEY_CHOSEN, next.chosen)
        }

        state.value = next
    }

    private fun read(): LibraryUpdateSettings {
        val defaults = LibraryUpdateSettings()

        return LibraryUpdateSettings(
            intervalHours = storage.getInt(KEY_INTERVAL, defaults.intervalHours),
            deviceRestrictions = storage.getStringSet(KEY_DEVICE, null)?.let { keys ->
                DeviceRestriction.entries.filterTo(HashSet()) { it.key in keys }
            } ?: defaults.deviceRestrictions,
            entryRestrictions = storage.getStringSet(KEY_ENTRY, null)?.let { keys ->
                EntryRestriction.entries.filterTo(HashSet()) { it.key in keys }
            } ?: defaults.entryRestrictions,
            includedShelves = storage.getStringSet(KEY_INCLUDED, null).orEmpty().toSet(),
            excludedShelves = storage.getStringSet(KEY_EXCLUDED, null).orEmpty().toSet(),
            refreshMetadata = storage.getBoolean(KEY_METADATA, defaults.refreshMetadata),
            chosen = storage.getBoolean(KEY_CHOSEN, defaults.chosen),
        )
    }
}

private fun shelvesOf(kept: Set<String>, account: Long): Set<Long> = kept.mapNotNullTo(HashSet()) { entry ->
    entry.split(SHELF_SEPARATOR).takeIf { it.size == 2 && it[0] == account.toString() }?.get(1)?.toLongOrNull()
}

private fun Set<String>.othersThan(account: Long): Set<String> =
    filterTo(HashSet()) { !it.startsWith("$account$SHELF_SEPARATOR") }
