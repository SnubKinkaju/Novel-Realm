package com.novelrealm.mobile.feature.socialfeed.post

import com.novelrealm.mobile.feature.socialfeed.timeline.FeedNavigation
import kotlinx.serialization.Serializable

/** A post and its replies; [focusReply] opens it with the reply bar focused and the keyboard up. */
@Serializable
data class PostRoute(val postId: Long, val revealed: Boolean = false, val focusReply: Boolean = false)

data class PostNavigation(val feed: FeedNavigation, val back: () -> Unit)
