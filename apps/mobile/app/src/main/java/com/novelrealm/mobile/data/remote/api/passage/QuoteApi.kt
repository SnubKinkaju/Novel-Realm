package com.novelrealm.mobile.data.remote.api.passage

import com.novelrealm.mobile.data.remote.dto.paging.DEFAULT_PAGE_SIZE
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.CreateQuoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.NovelQuoteCountDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteAnchorDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

interface QuoteApi {

    @POST("api/chapters/{chapterId}/quotes")
    suspend fun create(
        @Path("chapterId") chapterId: Long,
        @Body body: CreateQuoteRequestDto,
    ): QuoteDto

    /**
     * The collection, filtered and sorted by the server: the list is paged, so a filter or a sort applied by the app
     * would only reach the pages already loaded. [filters] holds the query parameters of a `QuoteFiltersDto`, from its
     * `toQueryMap()`.
     */
    @GET("api/me/quotes")
    suspend fun list(
        @QueryMap filters: Map<String, String>,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = DEFAULT_PAGE_SIZE,
    ): PageDto<QuoteDto>

    @GET("api/me/quotes/counts")
    suspend fun counts(): List<NovelQuoteCountDto>

    /** The only call that makes the server read a whole chapter: it is made only when the reader goes to the quote. */
    @GET("api/quotes/{quoteId}/anchor")
    suspend fun anchor(@Path("quoteId") quoteId: Long): QuoteAnchorDto

    @DELETE("api/quotes/{quoteId}")
    suspend fun delete(@Path("quoteId") quoteId: Long)
}
