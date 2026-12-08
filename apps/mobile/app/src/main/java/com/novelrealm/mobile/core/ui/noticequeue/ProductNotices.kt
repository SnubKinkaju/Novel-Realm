package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult

internal fun memberNotice(id: String, message: String, reversible: Boolean) =
    NrNotice(id, message, if (reversible) "Annuler" else null)

internal fun memberNotices(notices: List<NrNotice>, handled: (String, Boolean) -> Unit) =
    NrNoticeQueue(notices) { id, result -> handled(id, result == NrNoticeResult.Performed) }

/** The notices of [pending] removals, then [error] once; [resolve] hears how a removal's notice ended. */
internal fun removalNotices(pending: List<PendingCommit<*>>, error: String?, errorShown: () -> Unit,
    resolve: (String, Boolean) -> Unit): NrNoticeQueue {
    val removals = pending.map { it.notice }

    return NrNoticeQueue(removals + listOfNotNull(error?.let { NrNotice("error/$it", it) })) { id, result ->
        if (removals.any { it.id == id }) resolve(id, result == NrNoticeResult.Performed) else errorShown()
    }
}
