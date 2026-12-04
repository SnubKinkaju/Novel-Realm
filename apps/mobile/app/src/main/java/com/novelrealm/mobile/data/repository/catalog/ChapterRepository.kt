package com.novelrealm.mobile.data.repository.catalog

import com.novelrealm.mobile.data.remote.api.catalog.ChapterApi
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class ChapterRepository(private val chapterApi: ChapterApi) {

    suspend fun getChapters(novelId: Long): ApiResult<List<ChapterDto>> =
        safeApiCall { chapterApi.getChaptersByNovel(novelId) }

    suspend fun getChapter(id: Long): ApiResult<ChapterDetailDto> = safeApiCall { chapterApi.getChapter(id) }
}
