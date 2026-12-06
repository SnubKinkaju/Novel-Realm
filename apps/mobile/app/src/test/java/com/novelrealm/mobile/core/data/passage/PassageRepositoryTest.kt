package com.novelrealm.mobile.core.data.passage

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.Retrofit

private const val BASE_URL = "http://localhost/"
private const val CHAPTER_ID = 7L
private const val BLOCK_INDEX = 4
private const val FIRE = "🔥"
private const val COMMENT_JSON = """{"id":1,"userId":2,"pseudo":"Lia","avatarUrl":null,"body":"Quelle scène",
"spoiler":false,"mine":true,"createdAt":"2026-01-01T00:00:00Z","mentions":[],"gifUrl":null,
"gifPreviewUrl":null,"gifId":null,"gifWidth":null,"gifHeight":null,"reactions":[],"myReactions":[],"likes":0,"dislikes":0,"myVote":0,"replies":[]}"""
private const val ACTIVITY_JSON = """{"blocks":[{"blockIndex":4,"commentCount":2,"reactions":[{"emoji":"🔥","count":3}],
"myReactions":["🔥"]}],"orphanedComments":1}"""

/** What the repository sends through the generated client, checked on the wire, and what it reads back. */
class PassageRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun aCommentAlwaysSendsItsSpoilerFlagAndLeavesOutAnAbsentParent() = runTest {
        val server = ServerStub(COMMENT_JSON)
        val request = CreatePassageCommentRequest(blockIndex = BLOCK_INDEX, body = "Quelle scène", spoiler = false)

        repository(server).comment(CHAPTER_ID, request)

        val sent = Json.parseToJsonElement(server.body()).jsonObject
        assertEquals("POST /api/chapters/7/passages/comments", server.line())
        assertEquals(JsonPrimitive(false), sent["spoiler"])
        assertFalse(sent.containsKey("parentId"))
    }

    @Test
    fun theActivityOfEveryBlockIsReadInOneCall() = runTest {
        val server = ServerStub(ACTIVITY_JSON)

        val activity = repository(server).activity(CHAPTER_ID).dataOrNull()

        assertEquals("GET /api/chapters/7/activity", server.line())

        val expected = blockActivity(BLOCK_INDEX, 2, listOf(emojiTally(FIRE, 3)), listOf(FIRE))
        assertEquals(expected, activity?.blocks?.single())
        assertEquals(1L, activity?.orphanedComments)
    }

    private fun repository(server: ServerStub): PassageRepository {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        return PassageRepository(
            retrofit.create(PassageActivityApi::class.java),
            retrofit.create(PassageCommentApi::class.java),
        )
    }
}
