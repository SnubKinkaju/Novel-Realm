package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.CategoryApi
import com.novelrealm.client.model.AddNovelToCategoryRequest
import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.CategoryNameRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class CategoryRepository(private val categoryApi: CategoryApi) {

    suspend fun getCategories(): ApiResult<List<CategoryDetailResponse>> = safeApiCall { categoryApi.list() }

    suspend fun create(name: String): ApiResult<CategoryDetailResponse> =
        safeApiCall { categoryApi.create(CategoryNameRequest(name)) }

    suspend fun rename(id: Long, name: String): ApiResult<CategoryDetailResponse> =
        safeApiCall { categoryApi.rename(id, CategoryNameRequest(name)) }

    suspend fun delete(id: Long): ApiResult<Unit> = safeApiCall { categoryApi.delete(id) }

    suspend fun addNovel(categoryId: Long, novelId: Long): ApiResult<CategoryDetailResponse> =
        safeApiCall { categoryApi.addNovel(categoryId, AddNovelToCategoryRequest(novelId)) }

    suspend fun removeNovel(categoryId: Long, novelId: Long): ApiResult<Unit> =
        safeApiCall { categoryApi.removeNovel(categoryId, novelId) }
}
