package com.novelrealm.mobile.feature.socialfeed.interaction

import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.network.ApiResult

internal suspend fun SocialPublicationRepository.checkReply(action: PostAction.Reply):
    ApiResult<Pair<Long, SocialReplyResponse?>> {
    var cursor: String? = null

    while (true) {
        when (val result = postReplies(action.id, action.reveal, cursor)) {
            is ApiResult.Error -> return result
            is ApiResult.Success -> {
                val page = result.data
                val before = action.before ?: page.items.firstOrNull()?.id ?: 0L
                val recent = page.items.takeWhile { it.id > before }
                val match = recent.firstOrNull { it.mine && it.body == action.body.trim() }

                if (match != null || recent.size < page.items.size || page.nextCursor == null) {
                    return ApiResult.Success(before to match)
                }

                cursor = page.nextCursor
            }
        }
    }
}
