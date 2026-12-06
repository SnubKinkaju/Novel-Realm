package com.novelrealm.mobile.feature.socialfeed.interaction

import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.ReportReason
import com.novelrealm.client.model.SocialPostResponse

sealed interface PostAction {
    data class Read(val id: Long, val reveal: Boolean) : PostAction
    data class React(val post: SocialPostResponse, val reveal: Boolean) : PostAction
    data class Replies(val id: Long, val reveal: Boolean, val cursor: String?) : PostAction
    data class Reply(val id: Long, val reveal: Boolean, val body: String, val before: Long? = null) : PostAction
    data class Moderate(val post: SocialPostResponse, val command: PostModeration,
        val reason: ReportReason? = null) : PostAction
    data class Unmute(val author: Long) : PostAction

    /** The post whose deletion waits for its « Annuler », or null once it was cancelled. */
    data class Withdrawing(val post: SocialPostResponse?) : PostAction
    data class Publish(val key: String, val request: CreateSocialPostRequest) : PostAction
    data object ClearError : PostAction
    data object ClearNotice : PostAction
}

enum class PostModeration { Report, Mute, Block, Hide, Delete }
