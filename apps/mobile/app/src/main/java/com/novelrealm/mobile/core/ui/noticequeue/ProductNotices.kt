package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult

internal fun memberNotice(id: String, message: String, reversible: Boolean) =
    NrNotice(id, message, if (reversible) "Annuler" else null)

internal fun memberNotices(notices: List<NrNotice>, handled: (String, Boolean) -> Unit) =
    NrNoticeQueue(notices) { id, result -> handled(id, result == NrNoticeResult.Performed) }

internal data class RemovalNotice(val key: String, val message: String)

internal fun removalNotices(removals: List<RemovalNotice>, error: String?, errorShown: () -> Unit,
    resolve: (String, Boolean) -> Unit): NrNoticeQueue {
    val pending = removals.map { NrNotice("removal/${it.key}", it.message, "Annuler") } +
        listOfNotNull(error?.let { NrNotice("error/$it", it) })

    return NrNoticeQueue(pending) { id, result ->
        if (id.startsWith("removal/")) resolve(id.removePrefix("removal/"), result == NrNoticeResult.Performed)
        else errorShown()
    }
}
