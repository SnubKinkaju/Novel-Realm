package com.novelrealm.mobile.feature.settings.blocked

import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberNotice
import com.novelrealm.mobile.core.network.ApiResult

/** The members the viewer blocked, the last first, and the « Annuler » of the ones just unblocked. */
data class BlockedMembersUiState(
    val members: List<MemberSummaryResponse> = emptyList(),
    val cursor: String? = null,
    val loading: Boolean = true,
    val error: ApiResult.Error? = null,
    val notices: List<MemberNotice> = emptyList(),
)

sealed interface BlockedMembersAction {
    /** The first page again, each time the list shows, so a member unblocked from their profile leaves it. */
    data object Load : BlockedMembersAction
    data object More : BlockedMembersAction
    data class Unblock(val member: MemberSummaryResponse) : BlockedMembersAction
    data class NoticeHandled(val id: String, val undo: Boolean) : BlockedMembersAction
}
