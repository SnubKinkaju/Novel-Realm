package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifPageDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * The GIF search, through the server's proxy of the provider: the app never talks to the provider and holds no key.
 * `pos` is the opaque cursor of the next page, as the previous page returned it.
 */
interface GifApi {

    /** Whether the server is configured for GIFs; when it is not, the GIF button is hidden. */
    @GET("api/gifs/availability")
    suspend fun availability(): GifAvailabilityDto

    @GET("api/gifs/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = PAGE_SIZE,
        @Query("pos") cursor: String? = null,
    ): GifPageDto

    /** The trending GIFs, which the picker shows before anything is typed. */
    @GET("api/gifs/featured")
    suspend fun featured(
        @Query("limit") limit: Int = PAGE_SIZE,
        @Query("pos") cursor: String? = null,
    ): GifPageDto

    companion object {
        const val PAGE_SIZE = 24
    }
}
