package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse

/**
 * A [ChapterApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeChapterApi : ChapterApi {

    var onFindAllByNovel: suspend (Long) -> List<ChapterResponse> = { emptyList() }
    var onFindAllByEdition: suspend (Long) -> List<ChapterResponse> = { emptyList() }
    var onFindById: suspend (Long) -> ChapterDetailResponse = { throw UnsupportedOperationException() }

    override suspend fun findAllByNovel(novelId: Long): List<ChapterResponse> = onFindAllByNovel(novelId)

    override suspend fun findAllByEdition(editionId: Long): List<ChapterResponse> = onFindAllByEdition(editionId)

    override suspend fun findById(id: Long): ChapterDetailResponse = onFindById(id)
}
