package com.novelrealm.mobile.core.data.library.entry

import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.UpdateLibraryStatusRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class LibraryRepository(
    private val libraryEntryApi: LibraryEntryApi,
    private val membership: LibraryMembership = LibraryMembership(account = { null }),
) {

    suspend fun getLibrary(): ApiResult<List<LibraryEntryResponse>> {
        val mark = membership.mark()
        val result = safeApiCall { libraryEntryApi.list() }

        if (result is ApiResult.Success) membership.loaded(result.data.mapTo(HashSet()) { it.novel.id }, mark)

        return result
    }

    /** The novels of the library, from memory while [LibraryMembership] trusts it, else from the whole library. */
    suspend fun memberIds(): ApiResult<Set<Long>> =
        membership.fresh()?.let { ApiResult.Success(it) } ?: getLibrary().flatMap { books ->
            ApiResult.Success(books.mapTo(HashSet()) { it.novel.id })
        }

    /** A null [status] lets the server file the novel under [ReadingStatus.PLAN_TO_READ]. */
    suspend fun add(novelId: Long, status: ReadingStatus? = null): ApiResult<LibraryEntryResponse> =
        safeApiCall { libraryEntryApi.add(AddLibraryEntryRequest(novelId = novelId, status = status)) }
            .also { if (it is ApiResult.Success) membership.added(novelId) }

    suspend fun updateStatus(novelId: Long, status: ReadingStatus): ApiResult<LibraryEntryResponse> =
        safeApiCall { libraryEntryApi.updateStatus(novelId, UpdateLibraryStatusRequest(status)) }

    suspend fun remove(novelId: Long): ApiResult<Unit> = safeApiCall { libraryEntryApi.remove(novelId) }
        .also { if (it is ApiResult.Success) membership.removed(listOf(novelId)) }
}
