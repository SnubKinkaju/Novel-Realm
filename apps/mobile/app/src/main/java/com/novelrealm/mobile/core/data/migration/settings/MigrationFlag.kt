// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/domain/migration/models/MigrationFlag.kt and
// domain/src/main/java/tachiyomi/domain/source/interactor/SetMigrateSorting.kt.
// Modified for Novel Realm: the chapters and the categories only, as no custom cover, note or tracker exists here and
// the downloads stay with the old novel.
package com.novelrealm.mobile.core.data.migration.settings

/**
 * What a migration carries to the new novel besides the entry: Mihon's « Chapters » and « Categories », kept as Mihon's
 * bits of one number.
 */
enum class MigrationFlag(val flag: Int) {
    Chapters(0b00001),
    Categories(0b00010),
    ;

    companion object {
        fun fromBit(bit: Int): Set<MigrationFlag> = entries.filterTo(mutableSetOf()) { bit and it.flag != 0 }

        fun toBit(flags: Set<MigrationFlag>): Int = flags.fold(0) { bits, flag -> bits or flag.flag }
    }
}

/** How the Migrate tab sorts the sources of the library: by name, or by the count of their novels. */
enum class MigrationSortMode { Alphabetical, Total }

enum class MigrationSortDirection { Ascending, Descending }

/** Mihon's options of the migration sheet, kept between two migrations. */
data class MigrationSearchSettings(
    val hideUnmatched: Boolean = false,
    val hideWithoutUpdates: Boolean = false,
    val deepSearch: Boolean = false,
    val prioritizeByChapters: Boolean = false,
)
