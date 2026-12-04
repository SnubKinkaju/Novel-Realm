package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.MarkChapterReadRequest
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.SaveChapterPositionRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * The reading progress of a chapter as the screens keep it: they record a read mark or a position at once, before the
 * server answers, so this has no time of reading. [scrollPosition] is a percentage from 0 to 100.
 */
data class ChapterProgress(
    val chapterId: Long,
    val read: Boolean = false,
    val scrollPosition: Int = 0,
)

class ProgressRepository(private val chapterProgressApi: ChapterProgressApi) {

    suspend fun getNovelProgress(novelId: Long): ApiResult<List<ChapterProgress>> =
        safeApiCall { chapterProgressApi.novelProgress(novelId).map { it.toProgress() } }

    suspend fun getSummary(): ApiResult<List<NovelProgressSummaryResponse>> =
        safeApiCall { chapterProgressApi.summary() }

    suspend fun markRead(chapterId: Long, read: Boolean): ApiResult<ChapterProgressResponse> =
        safeApiCall { chapterProgressApi.setRead(chapterId, MarkChapterReadRequest(read)) }

    suspend fun markBatch(chapterIds: List<Long>, read: Boolean): ApiResult<List<ChapterProgressResponse>> =
        safeApiCall { chapterProgressApi.setReadBatch(BatchMarkChaptersReadRequest(chapterIds, read)) }

    suspend fun savePosition(chapterId: Long, percent: Int): ApiResult<ChapterProgressResponse> =
        safeApiCall { chapterProgressApi.savePosition(chapterId, SaveChapterPositionRequest(percent)) }
}

private fun ChapterProgressResponse.toProgress(): ChapterProgress =
    ChapterProgress(chapterId = chapterId, read = read, scrollPosition = scrollPosition)
