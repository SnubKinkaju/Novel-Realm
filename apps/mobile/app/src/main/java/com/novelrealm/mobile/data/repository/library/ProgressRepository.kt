package com.novelrealm.mobile.data.repository.library

import com.novelrealm.mobile.data.remote.api.library.ProgressApi
import com.novelrealm.mobile.data.remote.dto.library.BatchMarkChaptersReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.remote.dto.library.MarkChapterReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.NovelProgressSummaryDto
import com.novelrealm.mobile.data.remote.dto.library.SaveChapterPositionRequestDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class ProgressRepository(private val progressApi: ProgressApi) {

    suspend fun getNovelProgress(novelId: Long): ApiResult<List<ChapterProgressDto>> =
        safeApiCall { progressApi.getNovelProgress(novelId) }

    suspend fun getSummary(): ApiResult<List<NovelProgressSummaryDto>> = safeApiCall { progressApi.getSummary() }

    suspend fun markRead(chapterId: Long, read: Boolean): ApiResult<ChapterProgressDto> =
        safeApiCall { progressApi.markRead(chapterId, MarkChapterReadRequestDto(read)) }

    suspend fun markBatch(chapterIds: List<Long>, read: Boolean): ApiResult<List<ChapterProgressDto>> =
        safeApiCall { progressApi.markBatch(BatchMarkChaptersReadRequestDto(chapterIds, read)) }

    suspend fun savePosition(chapterId: Long, percent: Int): ApiResult<ChapterProgressDto> =
        safeApiCall { progressApi.savePosition(chapterId, SaveChapterPositionRequestDto(percent)) }
}
