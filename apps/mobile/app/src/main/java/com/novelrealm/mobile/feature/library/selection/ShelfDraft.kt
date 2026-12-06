// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.selection

import androidx.compose.ui.state.ToggleableState
import com.novelrealm.client.model.LibraryItemResponse

internal fun selectionState(items: List<LibraryItemResponse>, id: Long, changed: Boolean?): ToggleableState {
    if (changed != null) return ToggleableState(changed)

    return when (items.count { id in it.categoryIds }) {
        0 -> ToggleableState.Off
        items.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
}

internal data class ShelfDraft(val present: List<Long>, val absent: List<Long>) {
    fun choiceFor(id: Long): Boolean? = when (id) {
        in present -> true
        in absent -> false
        else -> null
    }

    fun toggle(id: Long, originals: List<LibraryItemResponse>): ShelfDraft {
        val original = selectionState(originals, id, null)
        val next = selectionState(originals, id, choiceFor(id)) != ToggleableState.On
        val cleared = ShelfDraft(present - id, absent - id)

        return when {
            original == ToggleableState.Indeterminate && choiceFor(id) == false -> cleared
            ToggleableState(next) == original -> cleared
            next -> cleared.copy(present = cleared.present + id)
            else -> cleared.copy(absent = cleared.absent + id)
        }
    }
}
