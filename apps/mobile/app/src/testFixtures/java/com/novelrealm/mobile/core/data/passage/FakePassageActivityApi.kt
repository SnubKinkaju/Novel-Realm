package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.client.model.ReactToPassageRequest

/**
 * A [PassageActivityApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakePassageActivityApi : PassageActivityApi {

    var onActivity: suspend (Long) -> ChapterActivityResponse = { chapterActivity() }
    var onEmojis: suspend () -> List<String> = { emptyList() }
    var onReact: suspend (ReactToPassageRequest) -> PassageReactionResponse = { throw UnsupportedOperationException() }

    override suspend fun activity(chapterId: Long): ChapterActivityResponse = onActivity(chapterId)

    override suspend fun emojis(): List<String> = onEmojis()

    override suspend fun react(chapterId: Long, reactToPassageRequest: ReactToPassageRequest): PassageReactionResponse =
        onReact(reactToPassageRequest)
}
