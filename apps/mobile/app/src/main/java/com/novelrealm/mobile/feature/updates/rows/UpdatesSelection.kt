// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the selection of app/src/main/java/eu/kanade/tachiyomi/ui/updates/
// UpdatesViewModel.kt (toggleSelection, toggleAllSelection, invertSelection).
// Modified for Novel Realm: an immutable value instead of the view model's array and set, so a test reads it alone.
package com.novelrealm.mobile.feature.updates.rows

/**
 * The chapters selected in Updates, and the first and last rows selected, from which a long press selects the rows
 * in between. [order] is always the chapters as the list shows them.
 */
data class UpdatesSelection(val ids: Set<Long> = emptySet(), val first: Int = -1, val last: Int = -1) {

    fun toggle(order: List<Long>, chapterId: Long, selected: Boolean, fromLongPress: Boolean): UpdatesSelection {
        val index = order.indexOf(chapterId)

        if (index < 0 || (chapterId in ids) == selected) return this

        // Only the rows shown count: the set may hold chapters a filter took out of the list
        val firstSelection = order.none { it in ids }
        val next = if (selected) ids + chapterId else ids - chapterId

        return when {
            selected && fromLongPress -> extend(order, index, next, firstSelection)
            !fromLongPress -> moveBounds(order, index, next, selected)
            else -> copy(ids = next)
        }
    }

    fun all(order: List<Long>): UpdatesSelection = UpdatesSelection(order.toSet())

    fun invert(order: List<Long>): UpdatesSelection = UpdatesSelection(order.filterNot { it in ids }.toSet())

    private fun extend(order: List<Long>, index: Int, next: Set<Long>, firstSelection: Boolean): UpdatesSelection =
        when {
            firstSelection -> UpdatesSelection(next, index, index)
            index < first -> UpdatesSelection(next + order.subList(index + 1, first), index, last)
            index > last -> UpdatesSelection(next + order.subList(last + 1, index), first, index)
            else -> copy(ids = next)
        }

    private fun moveBounds(order: List<Long>, index: Int, next: Set<Long>, selected: Boolean): UpdatesSelection =
        when {
            !selected && index == first -> copy(ids = next, first = order.indexOfFirst { it in next })
            !selected && index == last -> copy(ids = next, last = order.indexOfLast { it in next })
            selected && index < first -> copy(ids = next, first = index)
            selected && index > last -> copy(ids = next, last = index)
            else -> copy(ids = next)
        }
}
