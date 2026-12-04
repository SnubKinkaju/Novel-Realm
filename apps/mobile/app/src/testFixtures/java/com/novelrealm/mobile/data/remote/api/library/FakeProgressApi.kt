package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.BatchMarkChaptersReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.remote.dto.library.MarkChapterReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.NovelProgressSummaryDto
import com.novelrealm.mobile.data.remote.dto.library.SaveChapterPositionRequestDto

/**
 * A [ProgressApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeProgressApi : ProgressApi {

    var onGetNovelProgress: suspend (Long) -> List<ChapterProgressDto> = { emptyList() }
    var onGetSummary: suspend () -> List<NovelProgressSummaryDto> = { emptyList() }
    var onMarkRead: suspend (Long, MarkChapterReadRequestDto) -> ChapterProgressDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onMarkBatch: suspend (BatchMarkChaptersReadRequestDto) -> List<ChapterProgressDto> =
        { throw UnsupportedOperationException() }
    var onSavePosition: suspend (Long, SaveChapterPositionRequestDto) -> ChapterProgressDto =
        { _, _ -> throw UnsupportedOperationException() }

    override suspend fun getNovelProgress(novelId: Long): List<ChapterProgressDto> = onGetNovelProgress(novelId)

    override suspend fun getSummary(): List<NovelProgressSummaryDto> = onGetSummary()

    override suspend fun markRead(chapterId: Long, body: MarkChapterReadRequestDto): ChapterProgressDto =
        onMarkRead(chapterId, body)

    override suspend fun markBatch(body: BatchMarkChaptersReadRequestDto): List<ChapterProgressDto> = onMarkBatch(body)

    override suspend fun savePosition(chapterId: Long, body: SaveChapterPositionRequestDto): ChapterProgressDto =
        onSavePosition(chapterId, body)
}
