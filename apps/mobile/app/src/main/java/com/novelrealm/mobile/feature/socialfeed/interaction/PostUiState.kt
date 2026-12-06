package com.novelrealm.mobile.feature.socialfeed.interaction

import com.novelrealm.client.model.PostContentResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.client.model.UserResponse

/**
 * A post's page: the post, its replies and the reply just sent, what the member did to it, [me] for the avatar of the
 * reply bar, and [notice], a failure that undid what the member saw happen at once, such as a heart.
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
    val error: String? = null,
    val me: UserResponse? = null,
    val notice: String? = null,
)

internal fun PostUiState.display(row: SocialPostResponse): SocialPostResponse =
    if (row.spoilerHidden && revealedContent != null) row.copy(content = revealedContent, spoilerHidden = false)
    else row
