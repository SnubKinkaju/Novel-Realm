package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.withoutStatus
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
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
    val message: String,
    val memberId: Long? = null,
    val undo: MemberCommand? = null,
    val id: String = UUID.randomUUID().toString(),
)

fun MemberCommand.removalNotice(memberId: Long): MemberNotice? = when (this) {
    MemberCommand.Unfollow -> MemberNotice("Abonnement retiré", memberId, MemberCommand.Follow)
    MemberCommand.Mute -> MemberNotice("Lecteur en sourdine", memberId, MemberCommand.Unmute)
    else -> null
}

fun ApiResult.Error.memberMessage(): String = when (code) {
    null -> withoutStatus("Impossible de joindre le serveur.")
    HTTP_UNAUTHORIZED -> "Session expirée. Reconnectez-vous."
    else -> message
}
