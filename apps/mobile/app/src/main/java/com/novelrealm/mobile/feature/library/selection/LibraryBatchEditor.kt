package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.library.shelf.recreateShelf
import com.novelrealm.mobile.core.data.library.shelf.restoreDestination
import com.novelrealm.mobile.core.data.library.shelf.restoreOrder
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration
import com.novelrealm.mobile.core.ui.shelfchoice.toUiText
import com.novelrealm.mobile.feature.library.overview.LIBRARY_SELECTION_CHANGED
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.time.Duration
import java.time.Instant

internal data class BatchReceipt(val message: UiText? = null,
    val undo: List<LibraryUndo> = emptyList())

internal data class SelectionOutcome(val completed: Set<Long>, val receipt: BatchReceipt, val error: ApiResult.Error?)

internal data class UndoFailure(val message: UiText, val retry: LibraryUndo?)

private fun ApiResult<*>.failure(step: LibraryUndo): UndoFailure? {
    if (this !is ApiResult.Error) return null

    return UndoFailure(toUiText(), step.takeIf { code == null || code >= HTTP_INTERNAL_ERROR })
}

internal class LibraryBatchEditor(
    private val browse: LibraryBrowseRepository,
    private val filing: ShelfFilingRepository,
    private val entries: LibraryRepository,
    private val progress: ProgressRepository,
) {
    suspend fun applySelection(action: LibrarySelectionAction, before: List<LibraryItemResponse>,
        criteria: LibraryCriteria): SelectionOutcome {
        val completed = mutableSetOf<Long>()
        val undo = mutableListOf<LibraryUndo>()
        val rows = before.associateBy { it.novel.id }
        var failure: ApiResult.Error? = null

        for (batch in action.batches()) {
            val ids = batch.novelIds()

            when (val result = applyBatch(batch, ids.mapNotNull(rows::get), criteria)) {
                is ApiResult.Success -> {
                    completed += ids
                    undo += result.data.undo
                }
                is ApiResult.Error -> {
                    failure = result
                    break
                }
            }
        }

        val message = when {
            undo.isEmpty() -> null
            action is LibrarySelectionAction.Remove -> UiText.Plural(
                R.plurals.library_removed_novels_message, completed.size)
            else -> UiText.Plural(
                R.plurals.library_moved_novels_message, completed.size)
        }

        return SelectionOutcome(completed, BatchReceipt(message, undo), failure)
    }

    private suspend fun applyBatch(action: LibrarySelectionAction, before: List<LibraryItemResponse>,
        criteria: LibraryCriteria): ApiResult<BatchReceipt> =

        when (action) {
            is LibrarySelectionAction.File -> {
                browse.file(action.targets, action.present, action.absent).flatMap { after ->
                    val undo = filingUndo(before, after, action)
                    val disappears = when (criteria.scope) {
                        ShelfScopeType.CATEGORY -> criteria.categoryId in action.absent
                        ShelfScopeType.UNCATEGORIZED -> action.present.isNotEmpty()
                        else -> false
                    }

                    val receipt = if (disappears && undo.isNotEmpty()) BatchReceipt(action.notice(), undo)
                        else BatchReceipt()
                    ApiResult.Success(receipt)
                }
            }
            is LibrarySelectionAction.Remove -> remove(action, before)
            is LibrarySelectionAction.Mark -> mark(action)
        }

    private suspend fun remove(action: LibrarySelectionAction.Remove,
        before: List<LibraryItemResponse>): ApiResult<BatchReceipt> {
        val originals = before.associateBy { it.novel.id }
        val undo = action.targets.map { target ->
            val original = originals[target.novelId]?.takeIf { it.membershipVersion == target.membershipVersion }
                ?: return ApiResult.Error(HTTP_CONFLICT, "", reason = LIBRARY_SELECTION_CHANGED)
            LibraryUndo.Removal(original)
        }.sortedBy { it.entry.addedAt }

        return when (val result = browse.remove(action.targets)) {
            is ApiResult.Error -> result
            is ApiResult.Success -> ApiResult.Success(BatchReceipt(action.notice(), undo))
        }
    }

    private suspend fun mark(action: LibrarySelectionAction.Mark): ApiResult<BatchReceipt> {
        if (!action.read) return markUnread(action.ids)

        return browse.preview(action.ids).flatMap { preview ->
            if (preview.unreadChapters == 0) ApiResult.Success(BatchReceipt())
            else browse.mark(action.ids, preview.version).flatMap { ApiResult.Success(BatchReceipt()) }
        }
    }

    private suspend fun markUnread(ids: List<Long>): ApiResult<BatchReceipt> {
        for (id in ids) {
            val result = progress.getNovelProgress(id).flatMap { chapters ->
                val read = chapters.filter { it.read }.map { it.chapterId }

                if (read.isEmpty()) ApiResult.Success(emptyList()) else progress.markBatch(read, false)
            }

            if (result is ApiResult.Error) return result
        }

        return ApiResult.Success(BatchReceipt())
    }

    suspend fun undo(step: LibraryUndo): UndoFailure? = when (step) {
        is LibraryUndo.EmptyShelf -> filing.restoreShelf(step)
        is FilingUndo -> browse.file(listOf(step.target), step.present, step.absent).failure(step)
        is LibraryUndo.Removal -> restore(step)
    }

    private suspend fun restore(step: LibraryUndo.Removal): UndoFailure? {
        val original = step.entry
        val added = step.restoredAt?.let { ApiResult.Success(it) } ?: entries.add(original.novel.id, original.status)
            .flatMap { ApiResult.Success(it.addedAt) }

        return when (added) {
            is ApiResult.Error -> added.failure(step)
            is ApiResult.Success -> if (original.categoryIds.isEmpty()) null else restorePlacement(original, added.data)
        }
    }

    private suspend fun restorePlacement(original: LibraryItemResponse, added: String): UndoFailure? =
        when (val result = filing.entry(original.novel.id)) {
            is ApiResult.Error -> result.failure(LibraryUndo.Removal(original, added))
            is ApiResult.Success -> {
                val entry = result.data
                val current = sameAddition(added, entry.addedAt) &&
                    entry.categoryIds.isEmpty() && entry.status == original.status

                if (current) {
                    val target = SelectedEntryRequest(entry.membershipVersion, original.novel.id)
                    undo(FilingUndo(target, original.categoryIds, emptyList()))
                } else UndoFailure(UiText.Resource(R.string.ui_shelf_novel_changed_message), null)
            }
        }
}

private const val POSTGRES_MICROSECOND = 1_000L

private suspend fun ShelfFilingRepository.restoreShelf(step: LibraryUndo.EmptyShelf): UndoFailure? {
    val shelf = step.restoredId?.let { ShelfRestoration.Restored(it) } ?: recreateShelf(step.name)

    return when (shelf) {
        is ShelfRestoration.Conflict -> UndoFailure(shelf.toUiText(), null)
        is ShelfRestoration.Failure -> shelf.error.failure(step)
        is ShelfRestoration.Restored -> restoreShelfSettings(step, shelf.value)
    }
}

private suspend fun ShelfFilingRepository.restoreShelfSettings(step: LibraryUndo.EmptyShelf, id: Long): UndoFailure? {
    val restored = step.copy(restoredId = id)

    val orderFailure = step.nextId?.let { next ->
        when (val result = restoreOrder(id, next)) {
            is ShelfRestoration.Restored -> null
            is ShelfRestoration.Conflict -> UndoFailure(result.toUiText(), null)
            is ShelfRestoration.Failure -> result.error.failure(restored)
        }
    }

    return orderFailure ?: if (step.defaultDestination) {
        restoreDestination(id).failure(restored.copy(nextId = null))
    } else null
}

/** The insert response can carry nanoseconds while PostgreSQL stores microseconds. */
private fun sameAddition(added: String, stored: String): Boolean = added == stored ||
    Duration.between(Instant.parse(added), Instant.parse(stored)).abs() <= Duration.ofNanos(POSTGRES_MICROSECOND)
