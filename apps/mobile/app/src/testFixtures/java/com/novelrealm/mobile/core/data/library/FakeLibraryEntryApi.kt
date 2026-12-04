package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.UpdateLibraryStatusRequest

/**
 * A [LibraryEntryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail
 * or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeLibraryEntryApi : LibraryEntryApi {

    var onList: suspend () -> List<LibraryEntryResponse> = { emptyList() }
    var onAdd: suspend (AddLibraryEntryRequest) -> LibraryEntryResponse = { throw UnsupportedOperationException() }
    var onUpdateStatus: suspend (Long, UpdateLibraryStatusRequest) -> LibraryEntryResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onRemove: suspend (Long) -> Unit = {}

    override suspend fun list(): List<LibraryEntryResponse> = onList()

    override suspend fun add(addLibraryEntryRequest: AddLibraryEntryRequest): LibraryEntryResponse =
        onAdd(addLibraryEntryRequest)

    override suspend fun updateStatus(
        novelId: Long,
        updateLibraryStatusRequest: UpdateLibraryStatusRequest,
    ): LibraryEntryResponse = onUpdateStatus(novelId, updateLibraryStatusRequest)

    override suspend fun remove(novelId: Long) = onRemove(novelId)
}
