package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.ChapterFavoriteDto

/**
 * A [FavoriteApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeFavoriteApi : FavoriteApi {

    var onGetForNovel: suspend (Long) -> List<ChapterFavoriteDto> = { emptyList() }
    var onAdd: suspend (Long) -> ChapterFavoriteDto = { throw UnsupportedOperationException() }
    var onRemove: suspend (Long) -> Unit = {}

    override suspend fun getForNovel(novelId: Long): List<ChapterFavoriteDto> = onGetForNovel(novelId)

    override suspend fun add(chapterId: Long): ChapterFavoriteDto = onAdd(chapterId)

    override suspend fun remove(chapterId: Long) = onRemove(chapterId)
}
