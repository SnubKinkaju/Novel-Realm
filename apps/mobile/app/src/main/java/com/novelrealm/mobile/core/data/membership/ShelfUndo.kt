package com.novelrealm.mobile.core.data.membership

import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.mobile.core.data.library.shelf.missingShelfEntry
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration
import java.util.UUID

data class ShelfUndo(val before: LibraryItemResponse, val after: LibraryItemResponse?,
    val id: String = UUID.randomUUID().toString(), val retrying: Boolean = false)

internal class ShelfUndoWriter(private val shelves: ShelfFilingRepository, private val library: LibraryRepository) {
    suspend fun restore(novelId: Long, undo: ShelfUndo,
        placed: (LibraryItemResponse) -> Unit): ShelfRestoration<LibraryItemResponse> {
        val found = shelves.entry(novelId)

        if (found is ApiResult.Error && !found.missingShelfEntry) return ShelfRestoration.Failure(found)

        val current = (found as? ApiResult.Success)?.data
        val before = undo.before

        return when {
            undo.retrying && current?.categoryIds == before.categoryIds && current.status == before.status ->
                ShelfRestoration.Restored(current)
            current?.membershipVersion != undo.after?.membershipVersion || current?.status != undo.after?.status ->
                ShelfRestoration.Conflict.PlacementChanged
            else -> restoreEntry(novelId, before, current, placed)
        }
    }

    private suspend fun restoreEntry(novelId: Long, before: LibraryItemResponse, current: LibraryItemResponse?,
        placed: (LibraryItemResponse) -> Unit): ShelfRestoration<LibraryItemResponse> {
        val result = if (current != null && current.categoryIds == before.categoryIds) ApiResult.Success(current)
            else restorePlacement(novelId, before, current)

        val restored = when (result) {
            is ApiResult.Error -> return ShelfRestoration.Failure(result)
            is ApiResult.Success -> result.data
        }

        return when {
            restored.categoryIds != before.categoryIds -> ShelfRestoration.Conflict.PlacementChanged
            restored.status == before.status -> ShelfRestoration.Restored(restored)
            current == null && restored.status != ReadingStatus.PLAN_TO_READ ->
                ShelfRestoration.Conflict.PlacementChanged
            else -> {
                placed(restored)

                when (val status = library.updateStatus(novelId, before.status)) {
                    is ApiResult.Error -> ShelfRestoration.Failure(status)
                    is ApiResult.Success -> ShelfRestoration.Restored(restored.copy(status = before.status))
                }
            }
        }
    }

    private suspend fun restorePlacement(novelId: Long, before: LibraryItemResponse,
        current: LibraryItemResponse?): ApiResult<LibraryItemResponse> {
        val body = FilingRequest(expectedMembershipVersion = current?.membershipVersion,
            placement = ShelfPlacementRequest(before.categoryIds, emptyList()))

        return if (current == null) shelves.add(novelId, body) else shelves.replace(novelId, body)
    }
}
