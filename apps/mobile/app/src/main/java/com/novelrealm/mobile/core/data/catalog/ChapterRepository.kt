package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class ChapterRepository(private val chapterApi: ChapterApi) {

    /** The chapters of a novel, without their content. */
    suspend fun getChapters(novelId: Long): ApiResult<List<ChapterResponse>> =
        safeApiCall { chapterApi.findAllByNovel(novelId) }

    suspend fun getChapter(id: Long): ApiResult<ChapterDetailResponse> = safeApiCall { chapterApi.findById(id) }
}
