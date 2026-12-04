package com.novelrealm.mobile.data.remote.api.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.AddNovelToCategoryRequestDto
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryNameRequestDto

/**
 * A [CategoryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeCategoryApi : CategoryApi {

    var onGetCategories: suspend () -> List<CategoryDto> = { emptyList() }
    var onCreate: suspend (CategoryNameRequestDto) -> CategoryDto = { throw UnsupportedOperationException() }
    var onRename: suspend (Long, CategoryNameRequestDto) -> CategoryDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onDelete: suspend (Long) -> Unit = {}
    var onAddNovel: suspend (Long, AddNovelToCategoryRequestDto) -> CategoryDto =
        { _, _ -> throw UnsupportedOperationException() }
    var onRemoveNovel: suspend (Long, Long) -> Unit = { _, _ -> }

    override suspend fun getCategories(): List<CategoryDto> = onGetCategories()

    override suspend fun create(body: CategoryNameRequestDto): CategoryDto = onCreate(body)

    override suspend fun rename(id: Long, body: CategoryNameRequestDto): CategoryDto = onRename(id, body)

    override suspend fun delete(id: Long) = onDelete(id)

    override suspend fun addNovel(id: Long, body: AddNovelToCategoryRequestDto): CategoryDto = onAddNovel(id, body)

    override suspend fun removeNovel(id: Long, novelId: Long) = onRemoveNovel(id, novelId)
}
