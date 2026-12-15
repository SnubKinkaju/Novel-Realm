package com.novelrealm.mobile.core.data.library.entry

import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.UpdateLibraryStatusRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * The entries of the library: the novels it holds, their addition, their status and their removal, and [covers], the
 * headers each cover of the library is asked with, by novel.
 */
class LibraryRepository(
    private val libraryEntryApi: LibraryEntryApi,
    private val membership: LibraryMembership = LibraryMembership(account = { null }),
    private val covers: suspend () -> Map<Long, Map<String, String>> = { emptyMap() },
) {

    /** The headers of the cover of each novel of the library whose site has an added source, by the id of the novel. */
    suspend fun coverHeaders(): Map<Long, Map<String, String>> = covers()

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

    /**
     * A null [status] lets the server file the novel under [ReadingStatus.PLAN_TO_READ], and a null [editionId] under
     * its default edition, where a novel added from a site names the edition of that site.
     */
    suspend fun add(novelId: Long, status: ReadingStatus? = null, editionId: Long? = null) =
        safeApiCall { libraryEntryApi.add(AddLibraryEntryRequest(novelId, editionId, status)) }
            .also { if (it is ApiResult.Success) membership.added(novelId) }

    suspend fun updateStatus(novelId: Long, status: ReadingStatus): ApiResult<LibraryEntryResponse> =
        safeApiCall { libraryEntryApi.updateStatus(novelId, UpdateLibraryStatusRequest(status)) }

    suspend fun remove(novelId: Long): ApiResult<Unit> = safeApiCall { libraryEntryApi.remove(novelId) }
        .also { if (it is ApiResult.Success) membership.removed(listOf(novelId)) }
}
