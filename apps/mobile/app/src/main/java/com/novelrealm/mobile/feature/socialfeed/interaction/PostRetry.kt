package com.novelrealm.mobile.feature.socialfeed.interaction

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.submission.settlesSubmission
import com.novelrealm.mobile.core.network.ApiResult
import java.util.UUID

private const val REPLY_POST = "reply_post"
private const val REPLY_BODY = "reply_body"
private const val REPLY_KEY = "reply_key"

/** The reply bar restores its text after process death. Its pending request key must come back with it. */
internal suspend fun SavedStateHandle.submitReply(action: PostAction.Reply, posts: SocialPublicationRepository):
    ApiResult<SocialReplyResponse> {
    val body = action.body.trim()
    val key = get<String>(REPLY_KEY)?.takeIf {
        get<Long>(REPLY_POST) == action.id && get<String>(REPLY_BODY) == body
    } ?: UUID.randomUUID().toString()

    set(REPLY_POST, action.id)
    set(REPLY_BODY, body)
    set(REPLY_KEY, key)

    val result = posts.replyToPost(action.id, action.reveal, body, key)

    if (result.settlesSubmission) {
        remove<Long>(REPLY_POST)
        remove<String>(REPLY_BODY)
        remove<String>(REPLY_KEY)
    }

    return result
}

/** A page reloaded after a lost response may already count this reply, even below its first page. */
internal fun PostUiState.withConfirmedReply(row: SocialReplyResponse): PostUiState {
    if (replies.any { it.id == row.id }) return copy(sent = row.id)

    val older = nextCursor != null && replies.lastOrNull()?.let { it.id > row.id } == true

    return copy(replies = listOf(row) + replies, sent = row.id,
        post = if (older) post else post?.copy(replyCount = post.replyCount + 1))
}
