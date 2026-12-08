package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.client.model.SelectedEntryRequest

sealed interface LibrarySelectionAction {
    data class File(
        val targets: List<SelectedEntryRequest>,
        val present: List<Long>,
        val absent: List<Long>,
    ) : LibrarySelectionAction

    data class Remove(val targets: List<SelectedEntryRequest>) : LibrarySelectionAction
    data class Mark(val ids: List<Long>, val read: Boolean = true) : LibrarySelectionAction
}

internal fun novelCount(count: Int): String = if (count <= 1) "$count roman" else "$count romans"

internal fun LibrarySelectionAction.File.notice(): String =
    if (targets.size == 1) "Roman déplacé" else "${novelCount(targets.size)} déplacés"

internal fun LibrarySelectionAction.Remove.notice(): String =
    if (targets.size == 1) "Roman retiré" else "${novelCount(targets.size)} retirés"

private const val MAX_REQUEST_NOVELS = 100

internal fun LibrarySelectionAction.batches(): List<LibrarySelectionAction> = when (this) {
    is LibrarySelectionAction.File -> targets.chunked(MAX_REQUEST_NOVELS).map { copy(targets = it) }
    is LibrarySelectionAction.Remove -> targets.chunked(MAX_REQUEST_NOVELS).map { copy(targets = it) }
    is LibrarySelectionAction.Mark -> ids.chunked(MAX_REQUEST_NOVELS).map { copy(ids = it) }
}

internal fun LibrarySelectionAction.novelIds(): List<Long> = when (this) {
    is LibrarySelectionAction.File -> targets.map { it.novelId }
    is LibrarySelectionAction.Remove -> targets.map { it.novelId }
    is LibrarySelectionAction.Mark -> ids
}
