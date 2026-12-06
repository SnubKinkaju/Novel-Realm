package com.novelrealm.mobile.core.data.account

import androidx.annotation.Keep
import com.novelrealm.client.api.MemberFollowApi
import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.MemberSuggestionApi
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.SocialReportRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The lists of a member: [Known] are the followers the viewer follows; [Received] and [Sent] the viewer's requests. */
@Keep
@Serializable
enum class MemberListTab { Known, Followers, Following, Received, Sent }

/** A follow, an unfollow or a cancelled request that succeeded, so every list showing [memberId] can follow it. */
data class RelationChange(val memberId: Long, val relation: MemberRelationStatus)

/** [detached] runs the changes a screen asked for and may not see the end of. */
class RelationshipRepository(private val follows: MemberFollowApi, private val safety: MemberSafetyApi,
    private val suggestionApi: MemberSuggestionApi, private val detached: CoroutineScope) {
    private val reports = MutableSharedFlow<Long>()
    val reportedMembers = reports.asSharedFlow()
    private val changes = MutableSharedFlow<RelationChange>(extraBufferCapacity = CHANGE_BUFFER)
    val relationChanges = changes.asSharedFlow()
    private val hidden = MutableSharedFlow<Long>(extraBufferCapacity = CHANGE_BUFFER)

    /** Members no longer to suggest anywhere: dismissed, muted or blocked from any screen. */
    val unsuggested = hidden.asSharedFlow()

    suspend fun readers(tab: MemberListTab, memberId: Long, query: String, cursor: String?) = safeApiCall {
        when (tab) {
            MemberListTab.Known -> follows.knownFollowers(memberId, query, cursor)
            MemberListTab.Followers -> follows.followers(memberId, query, cursor)
            MemberListTab.Following -> follows.following(memberId, query, cursor)
            MemberListTab.Received -> follows.requests(query, cursor)
            MemberListTab.Sent -> follows.sentRequests(query, cursor)
        }
    }

    suspend fun search(query: String, cursor: String?) = safeApiCall { follows.search(query, cursor) }

    suspend fun suggestions(cursor: String?) = safeApiCall { suggestionApi.suggestions(cursor) }

    suspend fun similar(memberId: Long) = safeApiCall { suggestionApi.similar(memberId) }

    /** Every screen hides [memberId] at once, before the server answers, so none shows it while the call runs. */
    suspend fun dismiss(memberId: Long) = run {
        hidden.tryEmit(memberId)
        safeApiCall { suggestionApi.dismiss(memberId) }
    }

    suspend fun restore(memberId: Long) = safeApiCall { suggestionApi.restore(memberId) }

    suspend fun requestSummary() = safeApiCall { follows.requestSummary() }

    suspend fun change(memberId: Long, command: MemberCommand) = safeApiCall {
        when (command) {
            MemberCommand.Follow -> follows.follow(memberId).relation
            MemberCommand.Unfollow, MemberCommand.CancelRequest -> {
                follows.unfollow(memberId)
                MemberRelationStatus.NONE
            }
            else -> {
                moderate(memberId, command)
                null
            }
        }
    }.also { result ->
        val relation = result.dataOrNull()

        if (relation != null) changes.tryEmit(RelationChange(memberId, relation))

        if (result is ApiResult.Success && (command == MemberCommand.Mute || command == MemberCommand.Block)) {
            hidden.tryEmit(memberId)
        }
    }

    /** Sends [command] even once the screen that asked is gone, as a removal whose undo time ran out. */
    fun changeDetached(memberId: Long, command: MemberCommand): Job = detached.launch { change(memberId, command) }

    suspend fun report(memberId: Long, reason: String) = safeApiCall {
        safety.reportMember(memberId, SocialReportRequest(reason.trim()))
        reports.emit(memberId)
    }

    private suspend fun moderate(memberId: Long, command: MemberCommand) {
        when (command) {
            MemberCommand.Mute -> safety.mute(memberId)
            MemberCommand.Unmute -> safety.unmute(memberId)
            MemberCommand.Block -> safety.block(memberId)
            MemberCommand.Accept -> follows.accept(memberId)
            MemberCommand.Refuse -> follows.refuse(memberId)
            MemberCommand.RemoveFollower -> follows.removeFollower(memberId)
            else -> error("Expected a moderation command")
        }
    }

    private companion object {
        const val CHANGE_BUFFER = 16
    }
}
