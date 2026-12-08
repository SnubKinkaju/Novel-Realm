package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.CategoryApi
import com.novelrealm.client.model.AddNovelToCategoryRequest
import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.CategoryNameRequest

/**
 * A [CategoryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeCategoryApi : CategoryApi {

    var onList: suspend () -> List<CategoryDetailResponse> = { emptyList() }
    var onDetail: suspend (Long) -> CategoryDetailResponse = { throw UnsupportedOperationException() }
    var onCreate: suspend (CategoryNameRequest) -> CategoryDetailResponse = { throw UnsupportedOperationException() }
    var onRename: suspend (Long, CategoryNameRequest) -> CategoryDetailResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onDelete: suspend (Long, Boolean?) -> Unit = { _, _ -> }
    var onAddNovel: suspend (Long, AddNovelToCategoryRequest) -> CategoryDetailResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onRemoveNovel: suspend (Long, Long) -> Unit = { _, _ -> }

    override suspend fun list(): List<CategoryDetailResponse> = onList()

    override suspend fun detail(id: Long): CategoryDetailResponse = onDetail(id)

    override suspend fun create(categoryNameRequest: CategoryNameRequest): CategoryDetailResponse =
        onCreate(categoryNameRequest)

    override suspend fun rename(id: Long, categoryNameRequest: CategoryNameRequest): CategoryDetailResponse =
        onRename(id, categoryNameRequest)

    override suspend fun delete(id: Long, onlyIfEmpty: Boolean?) = onDelete(id, onlyIfEmpty)

    override suspend fun addNovel(
        id: Long,
        addNovelToCategoryRequest: AddNovelToCategoryRequest,
    ): CategoryDetailResponse = onAddNovel(id, addNovelToCategoryRequest)

    override suspend fun removeNovel(id: Long, novelId: Long) = onRemoveNovel(id, novelId)
}
