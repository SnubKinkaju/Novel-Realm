package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.model.MemberRelationStatus

enum class MemberCommand {
    Follow, Unfollow, CancelRequest, Mute, Unmute, Block, Unblock, Accept, Refuse, RemoveFollower,
}

fun MemberRelationStatus.followCommand(): MemberCommand? = when (this) {
    MemberRelationStatus.NONE -> MemberCommand.Follow
    MemberRelationStatus.FOLLOWING -> MemberCommand.Unfollow
    MemberRelationStatus.REQUESTED -> MemberCommand.CancelRequest
    else -> null
}
