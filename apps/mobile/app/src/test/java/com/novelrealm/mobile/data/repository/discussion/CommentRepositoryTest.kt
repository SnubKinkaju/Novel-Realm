package com.novelrealm.mobile.data.repository.discussion

import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.http.ApiResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOVEL_ID = 3L

class CommentRepositoryTest {

    @Test
    fun countsOfANovelAreKeyedByChapterId() = runTest {
        val commentApi = FakeCommentApi().apply {
            onGetCountsByNovel = { mapOf("12" to 4L, "13" to 1L, "not-an-id" to 9L) }
        }

        val result = CommentRepository(commentApi).getCountsByNovel(NOVEL_ID)

        assertEquals(ApiResult.Success(mapOf(12L to 4L, 13L to 1L)), result)
    }
}
