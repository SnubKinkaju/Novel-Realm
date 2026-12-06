package com.novelrealm.mobile.feature.messages.thread

import com.novelrealm.mobile.feature.messages.conversation.ConversationNotice
import com.novelrealm.mobile.feature.messages.conversation.ConversationUiState

/** Apply updates to the latest state because other operations can finish after the initial snapshot. */
internal class ConversationUpdates(
    val snapshot: () -> ConversationUiState,
    val submit: ((ConversationUiState) -> ConversationUiState) -> Unit,
) {
    /** Queues [notice] after the snackbars already waiting. */
    fun notify(notice: ConversationNotice) = submit { it.copy(notices = it.notices + notice) }
}
