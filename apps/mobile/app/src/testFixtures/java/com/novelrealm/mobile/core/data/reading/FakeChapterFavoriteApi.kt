package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterFavoriteApi
import com.novelrealm.client.model.ChapterFavoriteResponse

/**
 * A [ChapterFavoriteApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeChapterFavoriteApi : ChapterFavoriteApi {

    var onList: suspend () -> List<ChapterFavoriteResponse> = { emptyList() }
    var onListForNovel: suspend (Long) -> List<ChapterFavoriteResponse> = { emptyList() }
    var onAdd: suspend (Long) -> ChapterFavoriteResponse = { throw UnsupportedOperationException() }
    var onRemove: suspend (Long) -> Unit = {}

    override suspend fun list(): List<ChapterFavoriteResponse> = onList()

    override suspend fun listForNovel(novelId: Long): List<ChapterFavoriteResponse> = onListForNovel(novelId)

    override suspend fun add(chapterId: Long): ChapterFavoriteResponse = onAdd(chapterId)

    override suspend fun remove(chapterId: Long) = onRemove(chapterId)
}
