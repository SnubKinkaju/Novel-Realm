package com.novelrealm.mobile.core.data.passage

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.QuoteApi
import com.novelrealm.client.api.QuoteCardApi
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
private const val EMPTY_PAGE = """{"content":[],"page":0,"size":20,"totalElements":0,"totalPages":0}"""
private const val NOVEL_ID = 5L
private const val LAST_MONTH_DAYS = 30
private const val SECOND_PAGE = 1

/** The requests the repository sends through the generated client, checked on the wire: query strings and order. */
class QuoteRepositoryTest {

    @Test
    fun theFilterBecomesTheQueryOfTheCollection() = runTest {
        val server = ServerStub(EMPTY_PAGE)
        val filter = QuoteFilter(
            novelId = NOVEL_ID,
            query = "pluie",
            sort = QuoteFilter.SORT_OLDEST,
            days = LAST_MONTH_DAYS,
        )

        repository(server).list(filter, SECOND_PAGE)

        assertEquals("GET /api/me/quotes?novelId=5&q=pluie&sort=oldest&days=30&page=1&size=20", server.line())
    }

    @Test
    fun theDefaultFilterStillSendsTheSortAndThePeriodButNoBlankQuery() = runTest {
        val server = ServerStub(EMPTY_PAGE)

        val page = repository(server).list(QuoteFilter(query = " "), page = 0).dataOrNull()

        assertEquals("GET /api/me/quotes?sort=recent&days=0&page=0&size=20", server.line())
        assertTrue(page?.isLastPage == true)
    }

    private fun repository(server: ServerStub): QuoteRepository {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        return QuoteRepository(retrofit.create(QuoteApi::class.java), retrofit.create(QuoteCardApi::class.java))
    }
}
