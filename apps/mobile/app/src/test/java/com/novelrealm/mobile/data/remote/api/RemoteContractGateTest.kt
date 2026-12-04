package com.novelrealm.mobile.data.remote.api

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.mobile.data.remote.api.account.UserApi
import com.novelrealm.mobile.data.remote.api.catalog.NovelApi
import com.novelrealm.mobile.data.remote.api.passage.QuoteApi
import com.novelrealm.mobile.data.remote.dto.catalog.NovelFiltersDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteFiltersDto
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit

private const val BASE_URL = "http://localhost/"
private const val EMPTY_JSON = "{}"
private const val USER_JSON = """{"id":1,"pseudo":"Lia","email":"lia@example.org"}"""
private const val NOVEL_ID = 5L
private const val GENRE_ID = 3L
private const val LAST_MONTH_DAYS = 30
private const val SECOND_PAGE = 1

/** The requests the Retrofit declarations send, checked on the wire: paths, query strings and their order. */
class RemoteContractGateTest {

    @Test
    fun novelFiltersBecomeTheQueryOfTheCatalogue() = runTest {
        val server = ServerStub(EMPTY_JSON)
        val filters = NovelFiltersDto(query = "dune", genreId = GENRE_ID, status = "ONGOING", sort = "title")

        retrofit(server).create(NovelApi::class.java).getNovels(filters.toQueryMap(), page = SECOND_PAGE)

        assertEquals("GET /api/novels?q=dune&genreId=3&status=ONGOING&sort=title&page=1&size=20", server.line())
    }

    @Test
    fun unsetNovelFiltersAreLeftOut() = runTest {
        val server = ServerStub(EMPTY_JSON)

        retrofit(server).create(NovelApi::class.java).getNovels(NovelFiltersDto(query = " ").toQueryMap())

        assertEquals("GET /api/novels?page=0&size=20", server.line())
    }

    @Test
    fun quoteFiltersBecomeTheQueryOfTheCollection() = runTest {
        val server = ServerStub(EMPTY_JSON)
        val filters = QuoteFiltersDto(
            novelId = NOVEL_ID,
            query = "pluie",
            sort = QuoteFiltersDto.SORT_OLDEST,
            days = LAST_MONTH_DAYS,
        )

        retrofit(server).create(QuoteApi::class.java).list(filters.toQueryMap(), page = SECOND_PAGE)

        assertEquals("GET /api/me/quotes?novelId=5&q=pluie&sort=oldest&days=30&page=1&size=20", server.line())
    }

    @Test
    fun defaultQuoteFiltersStillSendTheSortAndThePeriod() = runTest {
        val server = ServerStub(EMPTY_JSON)

        retrofit(server).create(QuoteApi::class.java).list(QuoteFiltersDto().toQueryMap())

        assertEquals("GET /api/me/quotes?sort=recent&days=0&page=0&size=20", server.line())
    }

    @Test
    fun profileImagesHaveARouteEach() = runTest {
        val server = ServerStub(USER_JSON)
        val userApi = retrofit(server).create(UserApi::class.java)

        userApi.uploadImage("avatar", MultipartBody.Part.createFormData("file", "upload", ByteArray(1).toRequestBody()))
        assertEquals("POST /api/users/me/avatar", server.line())

        userApi.deleteImage("banner")
        assertEquals("DELETE /api/users/me/banner", server.line())
    }

    private fun retrofit(server: ServerStub): Retrofit =
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
}

/** Answers every request with [json] in place of the network, and keeps the last request. */
private class ServerStub(private val json: String) : Interceptor {

    private var received: Request? = null

    fun line(): String {
        val url = received?.url
        val query = url?.encodedQuery?.let { "?$it" }.orEmpty()
        return "${received?.method} ${url?.encodedPath}$query"
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        received = chain.request()
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(OK)
            .message("stub")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private companion object {
        const val OK = 200
    }
}
