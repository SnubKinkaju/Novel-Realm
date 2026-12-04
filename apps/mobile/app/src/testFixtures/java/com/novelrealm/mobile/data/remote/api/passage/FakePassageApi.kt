package com.novelrealm.mobile.data.remote.api.passage

import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.ChapterActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.CreatePassageCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto
import com.novelrealm.mobile.data.remote.dto.passage.ReactToPassageRequestDto

/**
 * A [PassageApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakePassageApi : PassageApi {

    var onActivity: suspend (Long) -> ChapterActivityDto = { ChapterActivityDto() }
    var onThread: suspend (blockIndex: Int) -> List<PassageCommentDto> = { emptyList() }
    var onComment: suspend (CreatePassageCommentRequestDto) -> PassageCommentDto =
        { throw UnsupportedOperationException() }
    var onReact: suspend (ReactToPassageRequestDto) -> PassageReactionDto = { throw UnsupportedOperationException() }
    var onReactToComment: suspend (Long, ReactToCommentRequestDto) -> CommentReactionsDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onVoteComment: suspend (Long, VoteRequestDto) -> CommentVotesDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onDelete: suspend (Long) -> Unit = {}

    override suspend fun activity(chapterId: Long): ChapterActivityDto = onActivity(chapterId)

    override suspend fun thread(chapterId: Long, blockIndex: Int): List<PassageCommentDto> = onThread(blockIndex)

    override suspend fun comment(chapterId: Long, body: CreatePassageCommentRequestDto): PassageCommentDto =
        onComment(body)

    override suspend fun react(chapterId: Long, body: ReactToPassageRequestDto): PassageReactionDto = onReact(body)

    override suspend fun reactToComment(annotationId: Long, body: ReactToCommentRequestDto): CommentReactionsDto =
        onReactToComment(annotationId, body)

    override suspend fun voteComment(annotationId: Long, body: VoteRequestDto): CommentVotesDto =
        onVoteComment(annotationId, body)

    override suspend fun delete(annotationId: Long) = onDelete(annotationId)
}
