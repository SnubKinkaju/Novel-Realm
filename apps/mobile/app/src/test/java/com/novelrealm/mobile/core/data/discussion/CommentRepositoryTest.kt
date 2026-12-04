package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val NOVEL_ID = 3L

class CommentRepositoryTest {

    @Test
    fun countsOfANovelAreKeyedByChapterId() = runTest {
        val commentApi = FakeChapterCommentApi().apply {
            onCountsByNovel = { mapOf("12" to 4L, "13" to 1L, "not-an-id" to 9L) }
        }

        val result = CommentRepository(commentApi, FakeChapterCommentFeedbackApi()).getCountsByNovel(NOVEL_ID)

        assertEquals(ApiResult.Success(mapOf(12L to 4L, 13L to 1L)), result)
    }
}
