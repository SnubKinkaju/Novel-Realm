package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterFavoriteApi
import com.novelrealm.client.model.ChapterFavoriteResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class FavoriteRepository(private val chapterFavoriteApi: ChapterFavoriteApi) {

    suspend fun getForNovel(novelId: Long): ApiResult<List<ChapterFavoriteResponse>> =
        safeApiCall { chapterFavoriteApi.listForNovel(novelId) }

    suspend fun add(chapterId: Long): ApiResult<ChapterFavoriteResponse> =
        safeApiCall { chapterFavoriteApi.add(chapterId) }

    suspend fun remove(chapterId: Long): ApiResult<Unit> = safeApiCall { chapterFavoriteApi.remove(chapterId) }
}
