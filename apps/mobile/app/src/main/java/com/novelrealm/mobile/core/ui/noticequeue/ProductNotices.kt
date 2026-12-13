package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.error.toUiText

internal fun memberNotice(id: String, feedback: MemberFeedback, reversible: Boolean): NrNotice {
    val message = when (feedback) {
        MemberFeedback.Unfollowed -> UiText.Resource(R.string.ui_member_unfollowed_message)
        MemberFeedback.Muted -> UiText.Resource(R.string.ui_member_muted_message)
        MemberFeedback.SuggestionHidden -> UiText.Resource(R.string.ui_member_hidden_message)
        is MemberFeedback.Unblocked -> UiText.Resource(R.string.ui_member_unblocked_message, listOf(feedback.pseudo))
        is MemberFeedback.Failure -> feedback.error.toUiText()
    }

    return memberNotice(id, message, reversible)
}

internal fun memberNotice(id: String, message: UiText, reversible: Boolean) =
    NrNotice(id, message, UiText.Resource(R.string.common_undo).takeIf { reversible })

internal fun memberNotice(id: String, message: String, reversible: Boolean) =
    memberNotice(id, UiText.Raw(message), reversible)

internal fun memberNotices(notices: List<NrNotice>, handled: (String, Boolean) -> Unit) =
    NrNoticeQueue(notices) { id, result -> handled(id, result == NrNoticeResult.Performed) }

/** The notices of [pending] removals, then [error] once; [resolve] hears how a removal's notice ended. */
internal fun removalNotices(pending: List<PendingCommit<*>>, error: UiText?, errorShown: () -> Unit,
    resolve: (String, Boolean) -> Unit): NrNoticeQueue {
    val removals = pending.map { it.notice }

    return NrNoticeQueue(removals + listOfNotNull(error?.let { NrNotice("error/$it", it) })) { id, result ->
        if (removals.any { it.id == id }) resolve(id, result == NrNoticeResult.Performed) else errorShown()
    }
}
