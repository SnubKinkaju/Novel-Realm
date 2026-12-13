package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

sealed interface LibrarySelectionAction {
    data class File(
        val targets: List<SelectedEntryRequest>,
        val present: List<Long>,
        val absent: List<Long>,
    ) : LibrarySelectionAction

    data class Remove(val targets: List<SelectedEntryRequest>) : LibrarySelectionAction
    data class Mark(val ids: List<Long>, val read: Boolean = true) : LibrarySelectionAction
}

internal fun novelCount(count: Int): UiText = UiText.Plural(R.plurals.library_novels_count, count)

internal fun LibrarySelectionAction.File.notice(): UiText =
    UiText.Plural(R.plurals.library_moved_novels_message, targets.size)

internal fun LibrarySelectionAction.Remove.notice(): UiText =
    UiText.Plural(R.plurals.library_removed_novels_message, targets.size)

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
