package com.novelrealm.mobile.feature.library.shelves

import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.overview.libraryMessage
import com.novelrealm.mobile.feature.library.selection.withNotice
import com.novelrealm.mobile.feature.library.selection.BatchReceipt
import com.novelrealm.mobile.feature.library.selection.LibraryUndo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The writes to the shelves of the library, one at a time: a failed one shows the shelves the server still holds, and
 * a landed one tells [changed].
 */
internal class ShelfWrites(
    private val scope: CoroutineScope,
    private val filing: ShelfFilingRepository,
    private val update: ((LibraryUiState) -> LibraryUiState) -> LibraryUiState,
    private val changed: () -> Unit,
) {
    fun edit(snapshot: LibraryUiState, action: LibraryAction) {
        if (snapshot.writingShelf) return

        when (action) {
            is LibraryAction.MoveShelf -> reorder(snapshot, action.shelfId, action.targetId)
            is LibraryAction.CreateShelf -> {
                val version = snapshot.summary?.shelfVersion

                if (version != null && action.name.isNotBlank()) write { filing.create(action.name.trim(), version) }
            }
            is LibraryAction.RenameShelf -> write { filing.rename(action.shelfId, action.name.trim()) }
            is LibraryAction.DeleteShelf -> deleteShelf(snapshot, action)
            is LibraryAction.ChooseDestination -> write { filing.setPreference(action.preference) }
            else -> Unit
        }
    }

    private fun reorder(snapshot: LibraryUiState, source: Long, destination: Long) {
        val summary = snapshot.summary ?: return
        val ids = summary.categories.map { it.id }.toMutableList()
        val target = ids.indexOf(destination)

        if (target < 0 || !ids.remove(source)) return

        ids.add(target, source)

        val rows = summary.categories.associateBy { it.id }
        update { it.copy(summary = summary.copy(categories = ids.mapNotNull(rows::get))) }
        write(previous = summary) { filing.reorder(ids, summary.shelfVersion) }
    }

    private fun deleteShelf(snapshot: LibraryUiState, action: LibraryAction.DeleteShelf) {
        val rows = snapshot.summary?.categories.orEmpty()
        val index = rows.indexOfFirst { it.id == action.shelfId }
        val shelf = rows.getOrNull(index) ?: return
        val undo = if (action.confirmedOccupied) emptyList() else listOf(
            LibraryUndo.EmptyShelf(shelf.name, rows.getOrNull(index + 1)?.id,
                snapshot.preference?.categoryId == shelf.id)
        )

        write(receipt = BatchReceipt(UiText.Resource(R.string.library_shelf_deleted_message)
            .takeIf { undo.isNotEmpty() }, undo)) {
            filing.delete(shelf.id, onlyIfEmpty = !action.confirmedOccupied)
        }
    }

    private fun write(previous: ShelfSummaryResponse? = null, receipt: BatchReceipt? = null,
        command: suspend () -> ApiResult<*>) {
        update { it.copy(writingShelf = true, shelfError = null) }
        scope.launch {
            val result = command()

            if (result is ApiResult.Error) {
                val summary = filing.summary().dataOrNull()
                val message = result.libraryMessage()
                update { it.copy(writingShelf = false, shelfError = message,
                    summary = summary ?: previous ?: it.summary).withNotice(message) }
            } else {
                update {
                    val ready = it.copy(writingShelf = false)

                    receipt?.message?.let { text -> ready.withNotice(text, receipt.undo) } ?: ready
                }

                changed()
            }
        }
    }
}
