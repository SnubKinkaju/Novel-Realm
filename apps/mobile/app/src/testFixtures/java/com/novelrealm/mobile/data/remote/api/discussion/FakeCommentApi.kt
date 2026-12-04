package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentCountDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.CreateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpdateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto

/**
 * A [CommentApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeCommentApi : CommentApi {

    var onGetComments: suspend (sort: String, page: Int) -> PageDto<ChapterCommentDto> = { _, _ -> PageDto() }
    var onGetCount: suspend (Long) -> CommentCountDto = { CommentCountDto() }
    var onGetCountsByNovel: suspend (Long) -> Map<String, Long> = { emptyMap() }
    var onCreate: suspend (CreateCommentRequestDto) -> ChapterCommentDto = { throw UnsupportedOperationException() }
    var onUpdate: suspend (Long, UpdateCommentRequestDto) -> ChapterCommentDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onReact: suspend (Long, ReactToCommentRequestDto) -> CommentReactionsDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onVote: suspend (Long, VoteRequestDto) -> CommentVotesDto = { _, _ -> throw UnsupportedOperationException() }
    var onDelete: suspend (Long) -> Unit = {}

    override suspend fun getComments(chapterId: Long, sort: String, page: Int, size: Int): PageDto<ChapterCommentDto> =
        onGetComments(sort, page)

    override suspend fun getCount(chapterId: Long): CommentCountDto = onGetCount(chapterId)

    override suspend fun getCountsByNovel(novelId: Long): Map<String, Long> = onGetCountsByNovel(novelId)

    override suspend fun create(chapterId: Long, body: CreateCommentRequestDto): ChapterCommentDto = onCreate(body)

    override suspend fun update(commentId: Long, body: UpdateCommentRequestDto): ChapterCommentDto =
        onUpdate(commentId, body)

    override suspend fun react(commentId: Long, body: ReactToCommentRequestDto): CommentReactionsDto =
        onReact(commentId, body)

    override suspend fun vote(commentId: Long, body: VoteRequestDto): CommentVotesDto = onVote(commentId, body)

    override suspend fun delete(commentId: Long) = onDelete(commentId)
}
