package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.AddLibraryEntryRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.dto.library.UpdateLibraryStatusRequestDto

/**
 * A [LibraryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeLibraryApi : LibraryApi {

    var onGetLibrary: suspend () -> List<LibraryEntryDto> = { emptyList() }
    var onAdd: suspend (AddLibraryEntryRequestDto) -> LibraryEntryDto = { throw UnsupportedOperationException() }
    var onUpdateStatus: suspend (Long, UpdateLibraryStatusRequestDto) -> LibraryEntryDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onRemove: suspend (Long) -> Unit = {}

    override suspend fun getLibrary(): List<LibraryEntryDto> = onGetLibrary()

    override suspend fun add(body: AddLibraryEntryRequestDto): LibraryEntryDto = onAdd(body)

    override suspend fun updateStatus(novelId: Long, body: UpdateLibraryStatusRequestDto): LibraryEntryDto =
        onUpdateStatus(novelId, body)

    override suspend fun remove(novelId: Long) = onRemove(novelId)
}
