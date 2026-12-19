package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.ChapterCommentApi
import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.CommentCountResponse
import com.novelrealm.client.model.CreateChapterCommentRequest
import com.novelrealm.client.model.PageResponseChapterCommentResponse
import com.novelrealm.client.model.UpdateChapterCommentRequest

/**
 * A [ChapterCommentApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer. A page left out of a call
 * fails it: the repository always names the page it wants.
 */
class FakeChapterCommentApi : ChapterCommentApi {

    var onList: suspend (sort: String?, page: Int) -> PageResponseChapterCommentResponse =
        { _, _ -> chapterCommentPage(emptyList()) }
    var onCount: suspend (Long) -> CommentCountResponse = { CommentCountResponse(0) }
    var onCountsByNovel: suspend (Long) -> Map<String, Long> = { emptyMap() }
    var onCreate: suspend (CreateChapterCommentRequest) -> ChapterCommentResponse =
        { throw UnsupportedOperationException() }
    var onUpdate: suspend (Long, UpdateChapterCommentRequest) -> ChapterCommentResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onDelete: suspend (Long) -> Unit = {}

    override suspend fun list(
        chapterId: Long,
        sort: String?,
        page: Int?,
        size: Int?,
    ): PageResponseChapterCommentResponse = onList(sort, checkNotNull(page))

    override suspend fun count(chapterId: Long): CommentCountResponse = onCount(chapterId)

    override suspend fun countsByNovel(novelId: Long): Map<String, Long> = onCountsByNovel(novelId)

    val submissionKeys = mutableListOf<String?>()

    override suspend fun create(
        chapterId: Long,
        createChapterCommentRequest: CreateChapterCommentRequest,
        idempotencyKey: String?,
    ): ChapterCommentResponse {
        submissionKeys += idempotencyKey

        return onCreate(createChapterCommentRequest)
    }

    override suspend fun update(
        commentId: Long,
        updateChapterCommentRequest: UpdateChapterCommentRequest,
    ): ChapterCommentResponse = onUpdate(commentId, updateChapterCommentRequest)

    override suspend fun delete(commentId: Long) = onDelete(commentId)
}
