package com.novelrealm.mobile.feature.socialfeed.suggestions

sealed interface SuggestedReadersAction {
    data class Follow(val memberId: Long) : SuggestedReadersAction
    data class Dismiss(val memberId: Long) : SuggestedReadersAction
    data class NoticeHandled(val id: String, val undo: Boolean) : SuggestedReadersAction
}
