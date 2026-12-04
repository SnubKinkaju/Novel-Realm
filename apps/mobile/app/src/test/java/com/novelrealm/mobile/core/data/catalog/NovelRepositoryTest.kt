package com.novelrealm.mobile.core.data.catalog

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.GenreApi
import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit

private const val BASE_URL = "http://localhost/"
private const val JSON_MEDIA_TYPE = "application/json"
private const val EMPTY_PAGE = """{"content":[],"page":0,"size":20,"totalElements":0,"totalPages":0}"""
private const val COMPLETED_NOVEL_PAGE = """{"content":[{"id":5,"title":"Dune","author":"Frank Herbert",
"description":"","coverImageUrl":null,"status":"COMPLETED","createdAt":"2026-01-01T00:00:00"}],
"page":0,"size":20,"totalElements":1,"totalPages":1}"""
private const val GENRE_ID = 3L
private const val SECOND_PAGE = 1

/** The requests the repository sends through the generated client, checked on the wire, and what it reads back. */
class NovelRepositoryTest {

    @Test
    fun theFiltersBecomeTheQueryOfTheCatalogue() = runTest {
        val server = ServerStub(EMPTY_PAGE)
        val filter = NovelFilter(query = "dune", genreId = GENRE_ID, status = NovelStatus.ONGOING, sort = "title")

        val result = repository(server).getNovels(SECOND_PAGE, filter)

        assertTrue(result is ApiResult.Success)
        assertEquals("GET /api/novels?q=dune&genreId=3&status=ONGOING&sort=title&page=1&size=20", server.line())
    }

    @Test
    fun unsetFiltersAndABlankQueryAreLeftOut() = runTest {
        val server = ServerStub(EMPTY_PAGE)

        repository(server).getNovels(page = 0, filter = NovelFilter(query = " "))

        assertEquals("GET /api/novels?page=0&size=20", server.line())
    }

    @Test
    fun theStatusOfANovelIsReadFromTheWire() = runTest {
        val page = repository(ServerStub(COMPLETED_NOVEL_PAGE)).getNovels(page = 0, filter = NovelFilter()).dataOrNull()

        assertEquals(NovelStatus.COMPLETED, page?.content?.single()?.status)
        assertEquals("Frank Herbert", page?.content?.single()?.author)
    }

    private fun repository(server: ServerStub): NovelRepository {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        return NovelRepository(retrofit.create(NovelApi::class.java), retrofit.create(GenreApi::class.java))
    }
}
