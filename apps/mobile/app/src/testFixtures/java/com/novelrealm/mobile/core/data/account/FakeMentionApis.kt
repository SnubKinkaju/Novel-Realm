package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.ChapterMentionApi
import com.novelrealm.client.api.PassageMentionApi
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.mobile.core.data.anchor.AnchorTrio

data class MentionQuery(val place: MentionPlace, val query: String?)

class FakeMentionApis : ChapterMentionApi, PassageMentionApi {

    val queries = mutableListOf<MentionQuery>()
    var onSuggest: suspend (MentionQuery) -> List<MentionSuggestionResponse> = { emptyList() }

    override suspend fun suggest(chapterId: Long, q: String?, replyTo: Long?): List<MentionSuggestionResponse> =
        answer(MentionQuery(MentionPlace.Chapter(chapterId, replyTo), q))

    override suspend fun suggest(
        chapterId: Long,
        block: Int,
        q: String?,
        replyTo: Long?,
        hash: String?,
        prev: String?,
        next: String?,
    ): List<MentionSuggestionResponse> {
        val anchor = hash?.let { AnchorTrio(it, prev, next) }

        return answer(MentionQuery(MentionPlace.Passage(chapterId, block, replyTo, anchor), q))
    }

    private suspend fun answer(query: MentionQuery): List<MentionSuggestionResponse> {
        queries += query

        return onSuggest(query)
    }
}
