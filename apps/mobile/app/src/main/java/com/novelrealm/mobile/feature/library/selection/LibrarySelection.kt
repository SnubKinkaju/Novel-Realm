// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryViewModel.kt
// (toggleSelection, toggleRangeSelection, selectAll, invertSelection and LastSelection).
// Modified for Novel Realm: the selection a value of its own, each change returning the next one, so that the view
// model only stores it.
package com.novelrealm.mobile.feature.library.selection

/** The novels selected in the library, and the last one pressed, from which a long press selects a range. */
data class LibrarySelection(val ids: Set<Long> = emptySet(), private val last: LastSelection? = null) {

    /** The novel pressed last, in its category. */
    data class LastSelection(val categoryId: Long, val novelId: Long)

    fun toggle(categoryId: Long, novelId: Long): LibrarySelection {
        val next = if (novelId in ids) ids - novelId else ids + novelId

        return LibrarySelection(next, LastSelection(categoryId, novelId).takeIf { novelId in next })
    }

    /**
     * Selects every novel between the last one pressed in the same category and [novelId], both included, among the
     * [items] of that category in their order; with no such novel, [novelId] alone.
     */
    fun toggleRange(categoryId: Long, novelId: Long, items: List<Long>): LibrarySelection {
        val lastIndex = last?.takeIf { it.categoryId == categoryId && it.novelId in ids }
            ?.let { items.indexOf(it.novelId) } ?: -1
        val currentIndex = items.indexOf(novelId)
        val added = if (lastIndex == -1 || currentIndex == -1) {
            listOf(novelId)
        } else {
            items.subList(minOf(lastIndex, currentIndex), maxOf(lastIndex, currentIndex) + 1)
        }

        return LibrarySelection(ids + added, LastSelection(categoryId, novelId))
    }

    fun selectAll(items: List<Long>): LibrarySelection = LibrarySelection(ids + items)

    fun invert(items: List<Long>): LibrarySelection {
        val (toRemove, toAdd) = items.partition { it in ids }

        return LibrarySelection(ids - toRemove.toSet() + toAdd)
    }
}
