package com.novelrealm.mobile.feature.messages.draft

import com.novelrealm.mobile.feature.messages.conversation.ConversationAction

/** What the composer asks of its screen: an action for the ViewModel, or the attachment sheet. */
internal data class ComposerEvents(
    val send: (ConversationAction) -> Unit,
    val attach: () -> Unit,
)
