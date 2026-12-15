package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException

private const val BASE_URL = "http://localhost/"
private const val JSON_MEDIA_TYPE = "application/json"
private const val EMPTY_PAGE = """{"content":[],"page":0,"size":20,"totalElements":0,"totalPages":0}"""
private const val COMPLETED_NOVEL_PAGE = """{"content":[{"id":5,"title":"Dune","author":"Frank Herbert",
"description":"","coverImageUrl":null,"status":"COMPLETED","createdAt":"2026-01-01T00:00:00"}],
"page":0,"size":20,"totalElements":1,"totalPages":1}"""
private const val GENRE_ID = 3L
private const val OTHER_GENRE_ID = 4L
private const val EXCLUDED_GENRE_ID = 8L
private const val SECOND_PAGE = 1
private const val NOVEL_ID = 19L

/** The requests the repository sends through the generated client, checked on the wire, and what it reads back. */
class NovelRepositoryTest {

    @Test
    fun theReaderAndTheTextOfItsChapterAskingForTheBookAtOnceShareOneRequest() = runTest {
        val gate = CompletableDeferred<Unit>()
        var asked = 0
        val repository = NovelRepository(FakeNovelApi().apply {
            onFindById = { id ->
                asked += 1
                gate.await()
                novelDetailResponse(id = id)
            }
        })

        val reader = async { repository.cardBook(NOVEL_ID) }
        val text = async { repository.cardBook(NOVEL_ID) }

        runCurrent()
        gate.complete(Unit)

        assertEquals(NOVEL_ID, reader.await()?.id)
        assertEquals(NOVEL_ID, text.await()?.id)
        assertEquals(1, asked)
    }

    @Test
    fun theFiltersBecomeTheQueryOfTheCatalogue() = runTest {
        val server = ServerStub(EMPTY_PAGE)
        val filter = NovelFilter(query = "dune", genres = setOf(OTHER_GENRE_ID, GENRE_ID),
            excludedGenres = setOf(EXCLUDED_GENRE_ID), status = NovelStatus.ONGOING, sort = "title", ascending = false)

        val result = repository(server).getNovels(SECOND_PAGE, filter)

        assertTrue(result is ApiResult.Success)
        assertEquals("GET /api/novels?q=dune&genreIds=3&genreIds=4&excludedGenreIds=8&status=ONGOING&sort=title" +
            "&direction=DESC&page=1&size=20", server.line())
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

    @Test
    fun anUndecodableDetailIsNotReplacedByTheDownloadedCopy() = runTest {
        val shelf = RecordingShelf()

        val result = repository(ServerStub("""{"id":"not a number"}"""), shelf).getNovelDetail(NOVEL_ID)

        assertEquals(ApiErrorKind.Decode, (result as ApiResult.Error).kind)
        assertEquals(emptyList<Long>(), shelf.asked)
    }

    @Test
    fun anUnreachableServerFallsBackToTheDownloadedCopy() = runTest {
        val shelf = RecordingShelf()
        val unreachable = Interceptor { throw IOException("timeout") }

        repository(unreachable, shelf).getNovelDetail(NOVEL_ID)

        assertEquals(listOf(NOVEL_ID), shelf.asked)
    }

    private fun repository(server: Interceptor, offline: OfflineShelf = OfflineShelf.Empty): NovelRepository {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        return NovelRepository(retrofit.create(NovelApi::class.java), offline)
    }
}

/** A device with nothing downloaded that remembers which novels the repository looked for. */
private class RecordingShelf : OfflineShelf {
    val asked = mutableListOf<Long>()

    override suspend fun chapter(chapterId: Long): ChapterText? = null

    override suspend fun chapters(novelId: Long): List<ChapterResponse> = emptyList()

    override suspend fun novel(novelId: Long): NovelDetailResponse? {
        asked += novelId

        return null
    }
}
