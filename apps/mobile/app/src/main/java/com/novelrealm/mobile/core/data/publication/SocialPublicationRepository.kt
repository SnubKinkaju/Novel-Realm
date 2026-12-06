package com.novelrealm.mobile.core.data.publication

import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.PostConversationApi
import com.novelrealm.client.api.PostModerationApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.SocialReplyRequest
import com.novelrealm.client.model.SocialReportRequest
import com.novelrealm.client.model.ReportReason
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** What happened to a post on one screen, which the others showing it apply at once. */
sealed interface PostChange {
    val id: Long

    data class Reacted(override val id: Long, val reacted: Boolean, val count: Long) : PostChange
    data class Replied(override val id: Long, val count: Long) : PostChange
    data class Deleted(override val id: Long) : PostChange
}

class SocialPublicationRepository(
    private val socialFeed: SocialFeedApi,
    private val postConversation: PostConversationApi,
    private val socialPublication: SocialPublicationApi,
    private val memberSafety: MemberSafetyApi,
    private val moderation: PostModerationApi,
    private val scope: CoroutineScope,
) {
    private val mutableChanges = MutableSharedFlow<PostChange>(extraBufferCapacity = CHANGES_BUFFER)

    /**
     * Runs [work] in the scope of the application, which outlives the screens: what a screen leaves to the server as
     * it closes, such as a deletion whose « Annuler » was still showing.
     */
    fun finishLater(work: suspend SocialPublicationRepository.() -> Unit) {
        scope.launch { work() }
    }

    /** The hearts, replies and deletions of posts, as the server confirmed them. */
    val changes: SharedFlow<PostChange> = mutableChanges.asSharedFlow()

    fun announce(change: PostChange) {
        mutableChanges.tryEmit(change)
    }

    suspend fun socialPost(id: Long, reveal: Boolean) = safeApiCall {
        if (reveal) socialFeed.reveal(id) else socialFeed.post(id)
    }

    suspend fun postReaction(id: Long, remove: Boolean, reveal: Boolean) = safeApiCall {
        if (remove) postConversation.removeReaction(id) else postConversation.react(id, reveal)
    }.also { result ->
        if (result is ApiResult.Success) {
            announce(PostChange.Reacted(id, result.data.reacted, result.data.reactionCount))
        }
    }

    suspend fun postReplies(id: Long, reveal: Boolean, cursor: String?) = safeApiCall {
        postConversation.replies(id, reveal, cursor)
    }

    suspend fun replyToPost(id: Long, reveal: Boolean, body: String) = safeApiCall {
        postConversation.reply(id, SocialReplyRequest(body.trim()), reveal)
    }

    suspend fun reportPost(id: Long, reason: ReportReason) = safeApiCall {
        memberSafety.reportPost(id, SocialReportRequest(reasonCode = reason))
    }

    /** « Masquer »: the post leaves the member's Fil, or comes back when [hidden] is false. */
    suspend fun hidePost(id: Long, hidden: Boolean) = safeApiCall {
        if (hidden) moderation.hide(id) else moderation.unhide(id)
    }

    suspend fun publishPost(key: String, request: CreateSocialPostRequest) = safeApiCall {
        socialPublication.publish(key, request)
    }

    suspend fun withdrawPost(id: Long) = safeApiCall { socialPublication.withdraw(id) }.also { result ->
        if (result is ApiResult.Success) announce(PostChange.Deleted(id))
    }

    private companion object {
        const val CHANGES_BUFFER = 16
    }
}
