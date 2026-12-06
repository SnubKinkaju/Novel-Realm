package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult

internal fun NovelLibraryUiState.shelfNotices(onAction: (NovelLibraryAction) -> Unit): NrNoticeQueue {
    val label = if (undo?.retrying == true) "Réessayer" else "Annuler"
    val item = undo?.let { change -> notice?.let { NrNotice(change.id, it, label) } }

    return NrNoticeQueue(listOfNotNull(item)) { id, result ->
        onAction(NovelLibraryAction.FinishNotice(id, result == NrNoticeResult.Performed))
    }
}
