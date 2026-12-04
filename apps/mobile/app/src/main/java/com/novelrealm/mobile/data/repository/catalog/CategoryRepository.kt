package com.novelrealm.mobile.data.repository.catalog

import com.novelrealm.mobile.data.remote.api.catalog.CategoryApi
import com.novelrealm.mobile.data.remote.dto.catalog.AddNovelToCategoryRequestDto
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryNameRequestDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class CategoryRepository(private val categoryApi: CategoryApi) {

    suspend fun getCategories(): ApiResult<List<CategoryDto>> = safeApiCall { categoryApi.getCategories() }

    suspend fun create(name: String): ApiResult<CategoryDto> =
        safeApiCall { categoryApi.create(CategoryNameRequestDto(name)) }

    suspend fun rename(id: Long, name: String): ApiResult<CategoryDto> =
        safeApiCall { categoryApi.rename(id, CategoryNameRequestDto(name)) }

    suspend fun delete(id: Long): ApiResult<Unit> = safeApiCall { categoryApi.delete(id) }

    suspend fun addNovel(categoryId: Long, novelId: Long): ApiResult<CategoryDto> =
        safeApiCall { categoryApi.addNovel(categoryId, AddNovelToCategoryRequestDto(novelId)) }

    suspend fun removeNovel(categoryId: Long, novelId: Long): ApiResult<Unit> =
        safeApiCall { categoryApi.removeNovel(categoryId, novelId) }
}
