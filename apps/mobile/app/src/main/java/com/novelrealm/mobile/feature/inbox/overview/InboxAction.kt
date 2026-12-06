package com.novelrealm.mobile.feature.inbox.overview

import com.novelrealm.client.model.SocialNoticeResponse

sealed interface InboxAction {
    data object Back : InboxAction
    data class OpenNovel(val id: Long) : InboxAction
    data class OpenMember(val id: Long) : InboxAction
    data object Retry : InboxAction
    data object LoadMore : InboxAction
    data class ShowUnreadOnly(val unreadOnly: Boolean) : InboxAction

    /** A tap on a row: the screen opens [notice], the latest of [ids], and the ViewModel marks them all read. */
    data class Open(val notice: SocialNoticeResponse, val ids: Set<String>) : InboxAction
    data object MarkAllRead : InboxAction
    data class ChangeRead(val ids: Set<String>, val read: Boolean) : InboxAction
    data class AnswerRequest(val notice: SocialNoticeResponse, val accept: Boolean) : InboxAction
    data object Unavailable : InboxAction
    data class MessageShown(val id: String) : InboxAction
}
