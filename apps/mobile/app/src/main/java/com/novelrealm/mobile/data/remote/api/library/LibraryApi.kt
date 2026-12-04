package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.AddLibraryEntryRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.dto.library.UpdateLibraryStatusRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface LibraryApi {

    @GET("api/library")
    suspend fun getLibrary(): List<LibraryEntryDto>

    @POST("api/library")
    suspend fun add(@Body body: AddLibraryEntryRequestDto): LibraryEntryDto

    @PATCH("api/library/{novelId}")
    suspend fun updateStatus(
        @Path("novelId") novelId: Long,
        @Body body: UpdateLibraryStatusRequestDto,
    ): LibraryEntryDto

    @DELETE("api/library/{novelId}")
    suspend fun remove(@Path("novelId") novelId: Long)
}
