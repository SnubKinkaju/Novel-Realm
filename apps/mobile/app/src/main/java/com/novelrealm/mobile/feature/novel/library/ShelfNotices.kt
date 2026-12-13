package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult

internal fun NovelLibraryUiState.shelfNotices(onAction: (NovelLibraryAction) -> Unit): NrNoticeQueue {
    val label = UiText.Resource(if (undo?.retrying == true) R.string.common_retry else R.string.common_undo)
    val item = undo?.let { change -> notice?.let { NrNotice(change.id, it, label) } }

    return NrNoticeQueue(listOfNotNull(item)) { id, result ->
        onAction(NovelLibraryAction.FinishNotice(id, result == NrNoticeResult.Performed))
    }
}
