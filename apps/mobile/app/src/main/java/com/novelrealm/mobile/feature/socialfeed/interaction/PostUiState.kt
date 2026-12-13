package com.novelrealm.mobile.feature.socialfeed.interaction

import com.novelrealm.client.model.PostContentResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.ui.noticequeue.PendingCommit
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R

/**
 * A post's page: the post, its replies and the reply just sent, what the member did to it, [me] for the avatar of the
 * reply bar, [notice], a failure that undid what the member saw happen at once, such as a heart, [deleting], the
 * deletion waiting for its « Annuler », and [removingReplies], the replies whose removal waits for theirs, each with
 * the place it held in the list.
 */
data class PostUiState(
    val busy: Boolean = false,
    val post: SocialPostResponse? = null,
    val revealed: Boolean = false,
    val revealedContent: PostContentResponse? = null,
    val replies: List<SocialReplyResponse> = emptyList(),
    val nextCursor: String? = null,
    val repliesLoaded: Boolean = false,
    val sent: Long? = null,
    val removed: PostModeration? = null,
    val published: Long? = null,
    val failed: PostAction? = null,
    val error: UiText? = null,
    val me: UserResponse? = null,
    val notice: UiText? = null,
    val deleting: List<PendingCommit<Long>> = emptyList(),
    val removingReplies: List<PendingCommit<IndexedValue<SocialReplyResponse>>> = emptyList(),
)

internal fun PostUiState.display(row: SocialPostResponse): SocialPostResponse =
    if (row.spoilerHidden && revealedContent != null) row.copy(content = revealedContent, spoilerHidden = false)
    else row

/** The reply leaves the list and the count at once, while its « Annuler » runs. */
internal fun PostUiState.removing(reply: SocialReplyResponse): PostUiState =
    copy(replies = replies.filterNot { it.id == reply.id }, post = post?.oneReplyLess())

/** A reported reply leaves the page and the count, as the server leaves it out of the reader's next reads. */
internal fun PostUiState.reported(reply: SocialReplyResponse): PostUiState =
    removing(reply).copy(notice = UiText.Resource(R.string.feed_reply_reported_message))

/** The reply comes back where it stood, and into the count. */
internal fun PostUiState.restoring(removed: IndexedValue<SocialReplyResponse>): PostUiState {
    val others = replies.filterNot { it.id == removed.value.id }

    return copy(replies = others.take(removed.index) + removed.value + others.drop(removed.index),
        post = post?.let { it.copy(replyCount = it.replyCount + 1) })
}

private fun SocialPostResponse.oneReplyLess() = copy(replyCount = (replyCount - 1).coerceAtLeast(0))
