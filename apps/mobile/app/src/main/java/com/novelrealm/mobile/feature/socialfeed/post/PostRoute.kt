package com.novelrealm.mobile.feature.socialfeed.post

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.feature.socialfeed.timeline.FeedNavigation
import kotlinx.serialization.Serializable

/** A post and its replies; [focusReply] opens it with the reply bar focused and the keyboard up. */
@Serializable
data class PostRoute(val postId: Long, val revealed: Boolean = false, val focusReply: Boolean = false) : NavKey

data class PostNavigation(val feed: FeedNavigation, val back: () -> Unit)
