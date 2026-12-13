package com.novelrealm.mobile.feature.messages.mailbox

import androidx.annotation.StringRes
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.PreferencesRequest
import com.novelrealm.client.model.UnreadResponse
import com.novelrealm.mobile.core.data.messages.Mailbox
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.messages.info.ReportStep
import java.time.Instant
import java.util.UUID

internal enum class MailboxCommand(@StringRes val active: Int, @StringRes val inactive: Int) {
    Archive(R.string.messages_mailbox_unarchive_label, R.string.messages_mailbox_archive_label),
    Mute(R.string.messages_mailbox_unmute_label, R.string.messages_mailbox_mute_label),
    Pin(R.string.messages_mailbox_unpin_label, R.string.messages_mailbox_pin_label);

    fun isActive(chat: DirectConversationResponse) = when (this) {
        Archive -> chat.archived
        Mute -> chat.muted
        Pin -> chat.pinned
    }

    fun patch(value: Boolean) = when (this) {
        Archive -> PreferencesRequest(archived = value)
        Mute -> PreferencesRequest(muted = value)
        Pin -> PreferencesRequest(pinned = value)
    }

    fun label(chat: DirectConversationResponse) = if (isActive(chat)) active else inactive
}

internal enum class MailboxNoticeKind { Archive, Accepted, Blocked }

/** A snackbar of the list: an archive to undo, an accepted request to open, or a member just blocked. */
internal data class MailboxUndo(val chatId: Long, val previous: Boolean,
    val kind: MailboxNoticeKind = MailboxNoticeKind.Archive, val pseudo: String = "",
    val id: String = UUID.randomUUID().toString()) {
    val label: UiText = when (kind) {
        MailboxNoticeKind.Accepted -> UiText.Resource(R.string.messages_mailbox_request_accepted_message)
        MailboxNoticeKind.Blocked -> UiText.Resource(R.string.messages_mailbox_member_blocked_message, listOf(pseudo))
        MailboxNoticeKind.Archive -> UiText.Resource(if (previous) R.string.messages_conversation_unarchive_message
            else R.string.messages_conversation_archive_message)
    }

    val actionLabel: UiText? = when (kind) {
        MailboxNoticeKind.Accepted -> UiText.Resource(R.string.messages_mailbox_open_notice_label)
        MailboxNoticeKind.Blocked -> null
        MailboxNoticeKind.Archive -> UiText.Resource(R.string.common_undo)
    }
}

/** The report or block step opened on a request from the list; no [report] means the block step. */
internal data class RequestSafety(val chat: DirectConversationResponse, val report: ReportStep? = null,
    val blocking: Boolean = false)

/** What the filter pills count, from the unread counts of the API. */
internal data class MailboxSummary(val requestCount: Long = 0, val requestUnread: Boolean = false,
    val unreadConversations: Long = 0)

/** A filter of the mailbox: the folder its list reads, and whether it keeps only the unread conversations. */
internal enum class MailboxFilter(@StringRes val label: Int, val folder: Mailbox, val unreadOnly: Boolean = false) {
    All(R.string.messages_mailbox_filter_all_label, Mailbox.Inbox),
    Unread(R.string.messages_mailbox_filter_unread_label, Mailbox.Inbox, unreadOnly = true),
    Requests(R.string.messages_mailbox_filter_requests_label, Mailbox.Requests),
    Archived(R.string.messages_mailbox_filter_archived_label, Mailbox.Archived);

    companion object {
        /** The filter a route names by its folder, « Toutes » for the inbox. */
        fun of(folder: String): MailboxFilter = when (folder) {
            Mailbox.Requests.name -> Requests
            Mailbox.Archived.name -> Archived
            Unread.name -> Unread
            else -> All
        }
    }
}

internal data class MailboxUiState(
    val folder: Mailbox,
    val query: String = "",
    val searching: Boolean = query.isNotEmpty(),
    val rows: List<DirectConversationResponse> = emptyList(),
    val next: String? = null,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: UiText? = null,
    val writeError: UiText? = null,
    val notices: List<MailboxUndo> = emptyList(),
    val typingUntil: Map<Long, Instant> = emptyMap(),
    val summary: MailboxSummary = MailboxSummary(),
    val answering: Set<Long> = emptySet(),
    val safety: RequestSafety? = null,
    val unreadOnly: Boolean = false,
) {
    val requestCount: Long get() = summary.requestCount

    /** The rows the list shows: only the unread ones under « Non lues ». */
    val shownRows: List<DirectConversationResponse> get() = if (unreadOnly) rows.filter { it.unreadCount > 0 } else rows

    /** « Non lues » keeps reading pages while the inbox holds unread conversations it has not met yet. */
    val missesUnread: Boolean get() = unreadOnly && next != null && shownRows.size < summary.unreadConversations

    val canLoadMore: Boolean get() = !loading && !loadingMore && next != null

    fun typing(chatId: Long, now: Instant): Boolean = typingUntil[chatId]?.isAfter(now) == true
}

internal fun MailboxUiState.changed(chat: DirectConversationResponse, command: MailboxCommand,
    previous: Boolean): MailboxUiState {
    val removed = command == MailboxCommand.Archive && when (folder) {
        Mailbox.Inbox -> chat.archived
        Mailbox.Archived -> !chat.archived
        Mailbox.Requests -> false
    }

    return if (removed) copy(rows = rows.filterNot { it.id == chat.id },
        notices = notices.filterNot { it.chatId == chat.id } + MailboxUndo(chat.id, previous))
    else copy(rows = rows.map { if (it.id == chat.id) chat else it })
}

/** Marks [chatId] as typing until [until], or stops it when [until] is null. */
internal fun MailboxUiState.withTyping(chatId: Long, until: Instant?): MailboxUiState =
    copy(typingUntil = if (until == null) typingUntil - chatId else typingUntil + (chatId to until))

internal fun MailboxUiState.withSummary(unread: UnreadResponse) = copy(summary = MailboxSummary(unread.requestCount,
    unread.requestUnreadCount > 0, unread.unreadConversationCount))

internal sealed interface MailboxAction {
    data class Search(val value: String?) : MailboxAction
    data class Change(val chat: DirectConversationResponse, val command: MailboxCommand) : MailboxAction
    data class MarkRead(val chat: DirectConversationResponse) : MailboxAction
    data class Accept(val chat: DirectConversationResponse) : MailboxAction
    data class Resolve(val id: String, val undo: Boolean) : MailboxAction
    data class OpenSafety(val chat: DirectConversationResponse, val block: Boolean) : MailboxAction
    data object CloseSafety : MailboxAction
    data class Report(val reason: String) : MailboxAction
    data object Block : MailboxAction
    data object Start : MailboxAction
    data object Stop : MailboxAction
    data object Retry : MailboxAction
    data object More : MailboxAction
}
