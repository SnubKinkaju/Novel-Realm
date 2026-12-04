package com.novelrealm.mobile.core.data.activity

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.MyCommentsApi
import com.novelrealm.client.model.Kind
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit

private const val BASE_URL = "http://localhost/"
private const val JSON_MEDIA_TYPE = "application/json"
private const val SECOND_PAGE = 1
private const val PASSAGE_BLOCK = 4
private const val FEED_PAGE = """{"content":[{"id":7,"kind":"PASSAGE","body":"Superbe.","spoiler":false,"reply":false,
"gifUrl":null,"gifPreviewUrl":null,"createdAt":"2026-01-02T10:00:00Z","novelId":1,"novelTitle":"Dune",
"novelCoverUrl":null,"chapterId":10,"chapterNumber":3,"chapterTitle":"Arrakis","blockIndex":4,
"passageExcerpt":"Il pleuvait."},{"id":6,"kind":"CHAPTER","body":"Bien.","spoiler":true,"reply":true,"gifUrl":null,
"gifPreviewUrl":null,"createdAt":"2026-01-01T10:00:00Z","novelId":1,"novelTitle":"Dune","novelCoverUrl":null,
"chapterId":10,"chapterNumber":3,"chapterTitle":"Arrakis","blockIndex":null,"passageExcerpt":null}],
"page":1,"size":20,"totalElements":22,"totalPages":2}"""

/** The feed of the user's comments, as the generated client asks for it on the wire and reads it back. */
class MyCommentRepositoryTest {

    private val server = ServerStub(FEED_PAGE)

    @Test
    fun theFeedAsksForThePageGivenAtTheDefaultSize() = runTest {
        repository().list(page = SECOND_PAGE)

        assertEquals("GET /api/users/me/comments?page=1&size=20", server.line())
    }

    @Test
    fun aPassageCommentIsReadWithItsBlockAndAChapterCommentWithout() = runTest {
        val feed = repository().list(page = SECOND_PAGE).dataOrNull()
        val (passage, chapter) = checkNotNull(feed).content

        assertEquals(Kind.PASSAGE, passage.kind)
        assertEquals(PASSAGE_BLOCK, passage.blockIndex)
        assertEquals("Il pleuvait.", passage.passageExcerpt)
        assertEquals(Kind.CHAPTER, chapter.kind)
        assertNull(chapter.blockIndex)
    }

    @Test
    fun theFeedTellsWhetherMorePagesFollow() = runTest {
        val feed = checkNotNull(repository().list(page = SECOND_PAGE).dataOrNull())

        assertEquals(SECOND_PAGE, feed.page)
        assertEquals(2, feed.totalPages)
        assertEquals(22L, feed.totalElements)
    }

    // The settings of the Json of the app container.
    private fun repository(): MyCommentRepository {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        return MyCommentRepository(retrofit.create(MyCommentsApi::class.java))
    }
}
