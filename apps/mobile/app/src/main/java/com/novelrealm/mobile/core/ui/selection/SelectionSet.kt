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
// Modified for Novel Realm to share the kit's range calculation across lists in their current display order.
package com.novelrealm.mobile.core.ui.selection

import com.novelrealm.mobile.core.designsystem.gesture.selectedRange

/** Each long press uses the current order, even after filtering or reversing the list. */
internal data class SelectionSet<Id>(val ids: Set<Id> = emptySet()) {
    fun toggle(order: List<Id>, id: Id, selected: Boolean, fromLongPress: Boolean): SelectionSet<Id> {
        if ((id in ids) == selected || id !in order) return this

        return SelectionSet(selectedRange(order, ids, id, fromLongPress).toSet())
    }

    fun all(order: List<Id>) = SelectionSet(order.toSet())

    fun invert(order: List<Id>) = SelectionSet(order.filterNot { it in ids }.toSet())
}
