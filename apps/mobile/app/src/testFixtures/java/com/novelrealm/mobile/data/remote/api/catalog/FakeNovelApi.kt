package com.novelrealm.mobile.data.remote.api.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.GenreDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto

/**
 * A [NovelApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeNovelApi : NovelApi {

    var onGetNovels: suspend (Map<String, String>, Int) -> PageDto<NovelDto> = { _, _ -> PageDto() }
    var onGetNovel: suspend (Long) -> NovelDetailDto = { throw UnsupportedOperationException() }
    var onGetGenres: suspend () -> List<GenreDto> = { emptyList() }

    override suspend fun getNovels(filters: Map<String, String>, page: Int, size: Int): PageDto<NovelDto> =
        onGetNovels(filters, page)

    override suspend fun getNovel(id: Long): NovelDetailDto = onGetNovel(id)

    override suspend fun getGenres(): List<GenreDto> = onGetGenres()
}
