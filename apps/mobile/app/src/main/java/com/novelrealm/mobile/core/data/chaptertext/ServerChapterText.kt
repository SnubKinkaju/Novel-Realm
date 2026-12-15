package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * The text the server stored when it read the chapter from its site, `GET /api/chapters/{id}`: the text of the
 * chapters before the phone read them from the sites, kept as a fallback while the server has it.
 */
class ServerChapterText(private val chapterApi: ChapterApi) : ChapterTextSource {

    override suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText> =
        when (val result = safeApiCall { chapterApi.findById(chapterId) }) {
            is ApiResult.Success -> {
                val text = result.data.toChapterText()

                ApiResult.Success(text.copy(editionId = chapter?.editionId, address = chapter?.address))
            }

            is ApiResult.Error -> result
        }
}
