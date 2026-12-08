package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.MarkChapterReadRequest
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.SaveChapterPositionRequest

/**
 * A [ChapterProgressApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeChapterProgressApi : ChapterProgressApi {

    var onNovelProgress: suspend (Long) -> List<ChapterProgressResponse> = { emptyList() }
    var onOpen: suspend (Long) -> Unit = {}
    var onFinish: suspend (Long) -> Unit = {}
    override suspend fun callOpen(chapterId: Long) = onOpen(chapterId)

    override suspend fun finish(chapterId: Long) = onFinish(chapterId)

    var onSummary: suspend () -> List<NovelProgressSummaryResponse> = { emptyList() }
    var onSetRead: suspend (Long, MarkChapterReadRequest) -> ChapterProgressResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onSetReadBatch: suspend (BatchMarkChaptersReadRequest) -> List<ChapterProgressResponse> =
        { throw UnsupportedOperationException() }
    var onSavePosition: suspend (Long, SaveChapterPositionRequest) -> ChapterProgressResponse =
        { _, _ -> throw UnsupportedOperationException() }

    override suspend fun novelProgress(novelId: Long): List<ChapterProgressResponse> = onNovelProgress(novelId)

    override suspend fun summary(): List<NovelProgressSummaryResponse> = onSummary()

    override suspend fun setRead(
        chapterId: Long,
        markChapterReadRequest: MarkChapterReadRequest,
    ): ChapterProgressResponse = onSetRead(chapterId, markChapterReadRequest)

    override suspend fun setReadBatch(
        batchMarkChaptersReadRequest: BatchMarkChaptersReadRequest,
    ): List<ChapterProgressResponse> = onSetReadBatch(batchMarkChaptersReadRequest)

    override suspend fun savePosition(
        chapterId: Long,
        saveChapterPositionRequest: SaveChapterPositionRequest,
    ): ChapterProgressResponse = onSavePosition(chapterId, saveChapterPositionRequest)
}
