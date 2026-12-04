package com.novelrealm.mobile.feature.inbox.overview

import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.mobile.feature.inbox.feed.ChapterDestination

sealed interface InboxAction {

    data object Back : InboxAction

    data object Retry : InboxAction

    data object LoadMore : InboxAction

    data class ShowUnreadOnly(val unreadOnly: Boolean) : InboxAction

    data object MarkAllRead : InboxAction

    /** Marks the notification read, then opens where it leads. */
    data class OpenNotification(val notification: NotificationResponse) : InboxAction

    /** Opens the reader where a comment of the user was written. */
    data class OpenChapter(val destination: ChapterDestination) : InboxAction
}
