package com.novelrealm.mobile.feature.messages.mailbox

import kotlinx.serialization.Serializable

/** [folder] names the filter the mailbox opens on: « Inbox », « Requests » or « Archived ». */
@Serializable
data class MailboxRoute(val folder: String = "Inbox")

data class MailboxNavigation(
    val onBack: () -> Unit,
    val onOpen: (Long) -> Unit,
    val onCompose: () -> Unit,
    val onSettings: () -> Unit = {},
    val onMember: (Long) -> Unit = {},
)
