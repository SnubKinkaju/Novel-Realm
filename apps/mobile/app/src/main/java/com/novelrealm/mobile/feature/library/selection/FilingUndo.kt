package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.SelectedEntryRequest

/** Undo must use the versions returned by the original batch or its own writes will appear stale. */
data class FilingUndo(val target: SelectedEntryRequest, val present: List<Long>, val absent: List<Long>) : LibraryUndo

internal fun filingUndo(before: List<LibraryItemResponse>, after: List<LibraryItemResponse>,
    action: LibrarySelectionAction.File): List<FilingUndo> {
    val originals = before.associateBy { it.novel.id }

    return after.mapNotNull { item ->
        val original = originals[item.novel.id] ?: return@mapNotNull null
        val expected = original.categoryIds.toSet() + action.present - action.absent.toSet()

        if (item.categoryIds.toSet() != expected) return@mapNotNull null

        val present = original.categoryIds - item.categoryIds.toSet()
        val absent = item.categoryIds - original.categoryIds.toSet()

        if (present.isEmpty() && absent.isEmpty()) null else {
            FilingUndo(SelectedEntryRequest(item.membershipVersion, item.novel.id), present, absent)
        }
    }
}
