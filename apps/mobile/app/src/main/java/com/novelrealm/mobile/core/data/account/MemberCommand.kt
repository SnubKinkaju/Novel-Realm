package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.mobile.core.ui.noticequeue.MemberFeedback
import java.util.UUID

enum class MemberCommand {
    Follow, Unfollow, CancelRequest, Mute, Unmute, Block, Unblock, Accept, Refuse, RemoveFollower,
}

fun MemberRelationStatus.followCommand(): MemberCommand? = when (this) {
    MemberRelationStatus.NONE -> MemberCommand.Follow
    MemberRelationStatus.FOLLOWING -> MemberCommand.Unfollow
    MemberRelationStatus.REQUESTED -> MemberCommand.CancelRequest
    else -> null
}

data class MemberNotice(
    val message: MemberFeedback,
    val memberId: Long? = null,
    val undo: MemberCommand? = null,
    val id: String = UUID.randomUUID().toString(),
)

fun MemberCommand.removalNotice(memberId: Long): MemberNotice? = when (this) {
    MemberCommand.Unfollow -> MemberNotice(MemberFeedback.Unfollowed, memberId, MemberCommand.Follow)
    MemberCommand.Mute -> MemberNotice(MemberFeedback.Muted, memberId, MemberCommand.Unmute)
    else -> null
}
