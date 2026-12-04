package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.ReviewDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewSummaryDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpsertReviewRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto

/**
 * A [ReviewApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeReviewApi : ReviewApi {

    var onGetReviews: suspend (page: Int) -> PageDto<ReviewDto> = { PageDto() }
    var onGetSummary: suspend (Long) -> ReviewSummaryDto = { throw UnsupportedOperationException() }
    var onGetMyReview: suspend (Long) -> ReviewDto = { throw UnsupportedOperationException() }
    var onUpsert: suspend (UpsertReviewRequestDto) -> ReviewDto = { throw UnsupportedOperationException() }
    var onDeleteMine: suspend (Long) -> Unit = {}

    override suspend fun getReviews(novelId: Long, page: Int, size: Int): PageDto<ReviewDto> = onGetReviews(page)

    override suspend fun getSummary(novelId: Long): ReviewSummaryDto = onGetSummary(novelId)

    override suspend fun getMyReview(novelId: Long): ReviewDto = onGetMyReview(novelId)

    override suspend fun upsert(novelId: Long, body: UpsertReviewRequestDto): ReviewDto = onUpsert(body)

    override suspend fun deleteMine(novelId: Long) = onDeleteMine(novelId)
}
