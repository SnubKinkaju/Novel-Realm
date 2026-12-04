package com.novelrealm.mobile.data.remote.api.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto

/**
 * A [ChapterApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeChapterApi : ChapterApi {

    var onGetChaptersByNovel: suspend (Long) -> List<ChapterDto> = { emptyList() }
    var onGetChapter: suspend (Long) -> ChapterDetailDto = { throw UnsupportedOperationException() }

    override suspend fun getChaptersByNovel(novelId: Long): List<ChapterDto> = onGetChaptersByNovel(novelId)

    override suspend fun getChapter(id: Long): ChapterDetailDto = onGetChapter(id)
}
