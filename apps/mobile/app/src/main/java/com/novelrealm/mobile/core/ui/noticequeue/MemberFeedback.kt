package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.core.network.ApiResult

sealed interface MemberFeedback {
    data object Unfollowed : MemberFeedback
    data object Muted : MemberFeedback
    data object SuggestionHidden : MemberFeedback
    data class Unblocked(val pseudo: String) : MemberFeedback
    data class Failure(val error: ApiResult.Error) : MemberFeedback
}
