package com.novelrealm.mobile.core.data.membership

import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.util.UUID

data class ShelfUndo(val before: LibraryItemResponse, val after: LibraryItemResponse?,
    val id: String = UUID.randomUUID().toString(), val retrying: Boolean = false)

private val changed = ApiResult.Error(HTTP_CONFLICT, "Le rangement a changé. Impossible d’annuler.")

internal class ShelfUndoWriter(private val shelves: ShelfFilingRepository, private val library: LibraryRepository) {
    suspend fun restore(novelId: Long, undo: ShelfUndo,
        placed: (LibraryItemResponse) -> Unit): ApiResult<LibraryItemResponse?> {
        val found = shelves.entry(novelId)

        if (found is ApiResult.Error && found.code != HTTP_NOT_FOUND) return found

        val current = (found as? ApiResult.Success)?.data
        val before = undo.before

        return when {
            undo.retrying && current?.categoryIds == before.categoryIds && current.status == before.status ->
                ApiResult.Success(current)
            current?.membershipVersion != undo.after?.membershipVersion || current?.status != undo.after?.status ->
                changed
            else -> restoreEntry(novelId, before, current, placed)
        }
    }

    private suspend fun restoreEntry(novelId: Long, before: LibraryItemResponse, current: LibraryItemResponse?,
        placed: (LibraryItemResponse) -> Unit): ApiResult<LibraryItemResponse> {
        val result = if (current != null && current.categoryIds == before.categoryIds) ApiResult.Success(current)
            else restorePlacement(novelId, before, current)

        if (result !is ApiResult.Success) return result

        val restored = result.data

        return when {
            restored.categoryIds != before.categoryIds -> changed
            restored.status == before.status -> result
            current == null && restored.status != ReadingStatus.PLAN_TO_READ -> changed
            else -> {
                placed(restored)

                when (val status = library.updateStatus(novelId, before.status)) {
                    is ApiResult.Error -> status
                    is ApiResult.Success -> ApiResult.Success(restored.copy(status = before.status))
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
