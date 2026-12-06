package com.novelrealm.mobile.core.data.account

import com.novelrealm.mobile.core.data.discussion.mentionSuggestion
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class UserRepositoryMentionTest {

    private val apis = FakeMentionApis().apply { onSuggest = { listOf(mentionSuggestion(2, "Bob")) } }
    private val repository = userRepository(mentionApis = apis)

    @Test
    fun eachPlaceAsksItsOwnEndpointWithTheMessageAnswered() = runTest {
        val chapter = MentionPlace.Chapter(chapterId = 7, replyTo = 11)
        val passage = MentionPlace.Passage(chapterId = 7, blockIndex = 3, replyTo = null)

        val result = repository.mentionSuggestions(chapter, "Bo")
        repository.mentionSuggestions(passage, "")

        assertEquals(ApiResult.Success(listOf(mentionSuggestion(2, "Bob"))), result)
        assertEquals(listOf(MentionQuery(chapter, "Bo"), MentionQuery(passage, "")), apis.queries)
    }

    @Test
    fun aFailureIsAnError() = runTest {
        apis.onSuggest = { throw IOException("offline") }

        assertTrue(repository.mentionSuggestions(MentionPlace.Chapter(chapterId = 7), "Bo") is ApiResult.Error)
    }
}
