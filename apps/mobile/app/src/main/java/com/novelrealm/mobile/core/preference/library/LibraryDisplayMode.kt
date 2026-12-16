// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/library/model/LibraryDisplayMode.kt.
// Modified for Novel Realm: the package.
package com.novelrealm.mobile.core.preference.library

/** How a grid of novels draws them: the library's, and the browse of a source. */
sealed interface LibraryDisplayMode {

    data object CompactGrid : LibraryDisplayMode
    data object ComfortableGrid : LibraryDisplayMode
    data object List : LibraryDisplayMode
    data object CoverOnlyGrid : LibraryDisplayMode

    object Serializer {
        fun deserialize(serialized: String): LibraryDisplayMode = LibraryDisplayMode.deserialize(serialized)

        fun serialize(value: LibraryDisplayMode): String = value.serialize()
    }

    companion object {
        val values by lazy { setOf(CompactGrid, ComfortableGrid, List, CoverOnlyGrid) }
        val default = CompactGrid

        fun deserialize(serialized: String): LibraryDisplayMode = when (serialized) {
            "COMFORTABLE_GRID" -> ComfortableGrid
            "COMPACT_GRID" -> CompactGrid
            "COVER_ONLY_GRID" -> CoverOnlyGrid
            "LIST" -> List
            else -> default
        }
    }

    fun serialize(): String = when (this) {
        ComfortableGrid -> "COMFORTABLE_GRID"
        CompactGrid -> "COMPACT_GRID"
        CoverOnlyGrid -> "COVER_ONLY_GRID"
        List -> "LIST"
    }
}
