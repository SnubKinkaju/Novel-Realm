package com.novelrealm.mobile.data.repository.library

import com.novelrealm.mobile.data.remote.api.library.FavoriteApi
import com.novelrealm.mobile.data.remote.dto.library.ChapterFavoriteDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class FavoriteRepository(private val favoriteApi: FavoriteApi) {

    suspend fun getForNovel(novelId: Long): ApiResult<List<ChapterFavoriteDto>> =
        safeApiCall { favoriteApi.getForNovel(novelId) }

    suspend fun add(chapterId: Long): ApiResult<ChapterFavoriteDto> = safeApiCall { favoriteApi.add(chapterId) }

    suspend fun remove(chapterId: Long): ApiResult<Unit> = safeApiCall { favoriteApi.remove(chapterId) }
}
