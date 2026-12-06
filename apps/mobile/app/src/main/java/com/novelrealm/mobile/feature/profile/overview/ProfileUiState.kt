package com.novelrealm.mobile.feature.profile.overview

import com.novelrealm.client.model.MemberAudience
import com.novelrealm.client.model.MemberAction
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MessagingCandidateResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberNotice
import com.novelrealm.mobile.core.data.account.removalNotice
import com.novelrealm.mobile.core.network.ApiResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ProfileUiState(
    val profile: MemberProfileResponse? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val busy: Boolean = false,
    val unavailable: Boolean = false,
    val preview: Boolean = false,
    val error: ApiResult.Error? = null,
    val notices: List<MemberNotice> = emptyList(),
    val similar: Boolean = false,
    val reach: MessagingCandidateResponse? = null,
    val fromConversation: Boolean = false,
) {
    val owner: Boolean get() = profile?.audience == MemberAudience.OWNER
}

private fun MemberProfileResponse.afterChange(command: MemberCommand,
    relation: MemberRelationStatus?): MemberProfileResponse? {
    if (command in reloadedCommands || (command == MemberCommand.Unfollow && privateProfile)) return null

    val nextRelation = relation ?: member.relation
    val nextMuted = muted && command != MemberCommand.Unmute

    val safety = if (nextMuted) MemberAction.UNMUTE else MemberAction.MUTE
    val follow = followAction(nextRelation, nextMuted)
    val nextActions = actions.filterNot { it in relationshipActions } + listOfNotNull(safety, follow)
    val delta = accepted(nextRelation) - accepted(member.relation)

    return copy(member = member.copy(relation = nextRelation), muted = nextMuted, actions = nextActions,
        followerCount = followerCount?.let { (it + delta).coerceAtLeast(0) })
}

/** What changes the profile beyond the relation: the server's next read draws it. */
private val reloadedCommands = setOf(MemberCommand.Block, MemberCommand.Unblock, MemberCommand.Mute)

private fun MemberProfileResponse.followAction(relation: MemberRelationStatus, muted: Boolean): MemberAction? =
    when (relation) {
        MemberRelationStatus.FOLLOWING -> MemberAction.UNFOLLOW
        MemberRelationStatus.REQUESTED -> MemberAction.CANCEL_REQUEST
        MemberRelationStatus.NONE -> when {
            muted || reported -> null
            privateProfile -> MemberAction.REQUEST_FOLLOW
            else -> MemberAction.FOLLOW
        }
        else -> null
    }

private fun accepted(relation: MemberRelationStatus) = if (relation == MemberRelationStatus.FOLLOWING) 1 else 0

private val relationshipActions = setOf(MemberAction.FOLLOW, MemberAction.REQUEST_FOLLOW, MemberAction.CANCEL_REQUEST,
    MemberAction.UNFOLLOW, MemberAction.MUTE, MemberAction.UNMUTE)

internal fun ProfileUiState.afterCommand(id: Long, command: MemberCommand, relation: MemberRelationStatus?,
    undoing: Boolean): ProfileUiState {
    val blocked = command == MemberCommand.Block
    val next = profile?.afterChange(command, relation)
    val notice = if (!undoing && next == null && profile?.audience in visibleAudiences) command.removalNotice(id)
        else null

    val pending = notices.filterNot { blocked || command.supersedes(it.undo) } + listOfNotNull(notice)

    val followed = command == MemberCommand.Follow && !undoing
    val left = command == MemberCommand.Unfollow || command == MemberCommand.CancelRequest

    return copy(profile = next, loading = true, busy = false, unavailable = false, error = null,
        notices = pending, similar = (similar || followed) && !left && !blocked)
}

private val visibleAudiences = setOf(MemberAudience.MEMBERS, MemberAudience.FOLLOWERS)

private fun MemberCommand.supersedes(undo: MemberCommand?): Boolean = when (this) {
    MemberCommand.Mute, MemberCommand.Unmute -> undo == MemberCommand.Mute || undo == MemberCommand.Unmute
    else -> undo == MemberCommand.Follow || undo == MemberCommand.Unfollow || undo == MemberCommand.CancelRequest
}

private val memberSinceFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)

/** The month and year a member joined, "mars 2026", in the device's zone; null when the server hides the date. */
internal fun memberSinceLabel(memberSince: String?, zone: ZoneId): String? = memberSince
    ?.let { runCatching { Instant.parse(it) }.getOrNull() }
    ?.let { memberSinceFormat.format(it.atZone(zone)) }
