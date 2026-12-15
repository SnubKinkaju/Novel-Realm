// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/domain/source/service/SourcePreferences.kt (the
// migration preferences).
// Modified for Novel Realm: a file of its own, beside the preferences of the sources.
package com.novelrealm.mobile.core.data.migration.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val SOURCES = "migration_sources"
private const val FLAGS = "migration_flags"
private const val SORT_MODE = "pref_migration_sorting"
private const val SORT_DIRECTION = "pref_migration_direction"
private const val HIDE_UNMATCHED = "migration_hide_unmatched"
private const val HIDE_WITHOUT_UPDATES = "migration_hide_without_updates"
private const val DEEP_SEARCH = "migration_deep_search"
private const val PRIORITIZE_BY_CHAPTERS = "migration_prioritize_by_chapters"
private const val SEPARATOR = "/"

/**
 * The choices of the member about migrations, under Mihon's keys: the target sources in the order they are searched,
 * what a move carries, the order of the Migrate tab, and the options of the migration sheet.
 */
class MigrationPreferencesStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences("migration-preferences", Context.MODE_PRIVATE))

    private val sourceList = MutableStateFlow(storage.getString(SOURCES, null).orEmpty().split(SEPARATOR)
        .mapNotNull(String::toLongOrNull))
    private val flagSet = MutableStateFlow(storage.getStringSet(FLAGS, null)
        ?.mapNotNull { name -> MigrationFlag.entries.firstOrNull { it.name == name } }?.toSet()
        ?: MigrationFlag.entries.toSet())
    private val mode = MutableStateFlow(storage.enumOf(SORT_MODE, MigrationSortMode.Alphabetical))
    private val direction = MutableStateFlow(storage.enumOf(SORT_DIRECTION, MigrationSortDirection.Ascending))
    private val search = MutableStateFlow(MigrationSearchSettings(storage.getBoolean(HIDE_UNMATCHED, false),
        storage.getBoolean(HIDE_WITHOUT_UPDATES, false), storage.getBoolean(DEEP_SEARCH, false),
        storage.getBoolean(PRIORITIZE_BY_CHAPTERS, false)))

    /** The ids of the target sources, the first searched first; empty until the member chose them. */
    val sources: StateFlow<List<Long>> = sourceList.asStateFlow()

    val flags: StateFlow<Set<MigrationFlag>> = flagSet.asStateFlow()

    val sortMode: StateFlow<MigrationSortMode> = mode.asStateFlow()

    val sortDirection: StateFlow<MigrationSortDirection> = direction.asStateFlow()

    val searchSettings: StateFlow<MigrationSearchSettings> = search.asStateFlow()

    fun setSources(ids: List<Long>) {
        sourceList.value = ids
        storage.edit { putString(SOURCES, ids.joinToString(SEPARATOR)) }
    }

    fun setFlags(flags: Set<MigrationFlag>) {
        flagSet.value = flags
        storage.edit { putStringSet(FLAGS, flags.map { it.name }.toSet()) }
    }

    fun setSortMode(value: MigrationSortMode) {
        mode.value = value
        storage.edit { putString(SORT_MODE, value.name) }
    }

    fun setSortDirection(value: MigrationSortDirection) {
        direction.value = value
        storage.edit { putString(SORT_DIRECTION, value.name) }
    }

    fun setSearchSettings(settings: MigrationSearchSettings) {
        search.value = settings
        storage.edit {
            putBoolean(HIDE_UNMATCHED, settings.hideUnmatched)
            putBoolean(HIDE_WITHOUT_UPDATES, settings.hideWithoutUpdates)
            putBoolean(DEEP_SEARCH, settings.deepSearch)
            putBoolean(PRIORITIZE_BY_CHAPTERS, settings.prioritizeByChapters)
        }
    }
}

private inline fun <reified T : Enum<T>> SharedPreferences.enumOf(key: String, default: T): T =
    getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
