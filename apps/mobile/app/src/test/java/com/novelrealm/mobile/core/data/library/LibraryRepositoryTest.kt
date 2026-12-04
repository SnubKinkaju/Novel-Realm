package com.novelrealm.mobile.core.data.library

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.ReadingStatus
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

private const val NOVEL_ID = 5L
private const val JSON_MEDIA_TYPE = "application/json"

private fun libraryJson(status: String) = """
    [{"novel":{"id":5,"title":"Dune","author":"Frank Herbert","description":"","coverImageUrl":null,
    "status":"COMPLETED","createdAt":"2026-01-01T00:00:00Z"},"status":"$status","addedAt":"2026-01-02T00:00:00Z"}]
""".trimIndent()

private const val ENTRY_JSON = """{"novel":{"id":5,"title":"Dune","author":"","description":"","coverImageUrl":null,
"status":"ONGOING","createdAt":"2026-01-01T00:00:00Z"},"status":"PLAN_TO_READ","addedAt":"2026-01-02T00:00:00Z"}"""

/** The generated client on the wire: the JSON of the API decodes into its models, and the requests keep their body. */
class LibraryRepositoryTest {

    @Test
    fun theStatusesOfAnEntryAndOfItsNovelDecodeIntoTheirEnums() = runTest {
        val entry = repository(ServerStub(libraryJson("PAUSED"))).getLibrary().dataOrNull()?.single()

        assertEquals(ReadingStatus.PAUSED, entry?.status)
        assertEquals(NovelStatus.COMPLETED, entry?.novel?.status)
    }

    @Test
    fun aStatusTheAppDoesNotKnowFailsTheCallInsteadOfCrashing() = runTest {
        val result = repository(ServerStub(libraryJson("ABANDONED"))).getLibrary()

        assertTrue(result is ApiResult.Error)
    }

    @Test
    fun addingWithoutAStatusLeavesItOutOfTheBody() = runTest {
        val server = ServerStub(ENTRY_JSON)

        repository(server).add(NOVEL_ID)

        assertEquals("""{"novelId":5}""", server.body())
    }

    private fun repository(server: ServerStub): LibraryRepository {
        // The settings of the app's own Json, in AppContainer.
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val retrofit = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        return LibraryRepository(retrofit.create(LibraryEntryApi::class.java))
    }
}
