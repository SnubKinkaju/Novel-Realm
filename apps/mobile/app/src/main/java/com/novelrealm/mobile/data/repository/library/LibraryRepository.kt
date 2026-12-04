package com.novelrealm.mobile.data.repository.library

import com.novelrealm.mobile.data.remote.api.library.LibraryApi
import com.novelrealm.mobile.data.remote.dto.library.AddLibraryEntryRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.dto.library.UpdateLibraryStatusRequestDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class LibraryRepository(private val libraryApi: LibraryApi) {

    suspend fun getLibrary(): ApiResult<List<LibraryEntryDto>> = safeApiCall { libraryApi.getLibrary() }

    suspend fun add(novelId: Long, status: String? = null): ApiResult<LibraryEntryDto> =
        safeApiCall { libraryApi.add(AddLibraryEntryRequestDto(novelId = novelId, status = status)) }

    suspend fun updateStatus(novelId: Long, status: String): ApiResult<LibraryEntryDto> =
        safeApiCall { libraryApi.updateStatus(novelId, UpdateLibraryStatusRequestDto(status)) }

    suspend fun remove(novelId: Long): ApiResult<Unit> = safeApiCall { libraryApi.remove(novelId) }
}
