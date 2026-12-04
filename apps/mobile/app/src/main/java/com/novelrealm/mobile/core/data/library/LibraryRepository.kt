package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.UpdateLibraryStatusRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class LibraryRepository(private val libraryEntryApi: LibraryEntryApi) {

    suspend fun getLibrary(): ApiResult<List<LibraryEntryResponse>> = safeApiCall { libraryEntryApi.list() }

    /** A null [status] lets the server file the novel under [ReadingStatus.PLAN_TO_READ]. */
    suspend fun add(novelId: Long, status: ReadingStatus? = null): ApiResult<LibraryEntryResponse> =
        safeApiCall { libraryEntryApi.add(AddLibraryEntryRequest(novelId = novelId, status = status)) }

    suspend fun updateStatus(novelId: Long, status: ReadingStatus): ApiResult<LibraryEntryResponse> =
        safeApiCall { libraryEntryApi.updateStatus(novelId, UpdateLibraryStatusRequest(status)) }

    suspend fun remove(novelId: Long): ApiResult<Unit> = safeApiCall { libraryEntryApi.remove(novelId) }
}
