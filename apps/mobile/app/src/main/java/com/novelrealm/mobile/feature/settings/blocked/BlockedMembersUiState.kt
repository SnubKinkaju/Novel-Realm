package com.novelrealm.mobile.feature.settings.blocked

import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.ui.noticequeue.MemberFeedback
import com.novelrealm.mobile.core.network.ApiResult

/** The members the viewer blocked, most recent first, and any failures to unblock them. */
data class BlockedMembersUiState(
    val members: List<MemberSummaryResponse> = emptyList(),
    val cursor: String? = null,
    val loading: Boolean = true,
    val error: ApiResult.Error? = null,
    val notices: List<MemberFeedback> = emptyList(),
)

sealed interface BlockedMembersAction {
    /** The first page again, each time the list shows, so a member unblocked from their profile leaves it. */
    data object Load : BlockedMembersAction
    data object More : BlockedMembersAction
    data class Unblock(val member: MemberSummaryResponse) : BlockedMembersAction
    data class NoticeHandled(val id: String) : BlockedMembersAction
}
