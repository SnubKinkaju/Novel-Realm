package com.novelrealm.mobile.feature.member.search

import com.novelrealm.mobile.core.ui.person.PersonIdentity

sealed interface ReaderSearchAction {
    data class Query(val text: String) : ReaderSearchAction
    data object Refresh : ReaderSearchAction
    data object Retry : ReaderSearchAction
    data object More : ReaderSearchAction
    data class Follow(val memberId: Long) : ReaderSearchAction
    data class Opened(val person: PersonIdentity) : ReaderSearchAction
    data class Dismiss(val memberId: Long) : ReaderSearchAction
    data class ForgetRecent(val memberId: Long) : ReaderSearchAction
    data object ClearRecents : ReaderSearchAction
    data class NoticeHandled(val id: String, val undo: Boolean) : ReaderSearchAction
}
