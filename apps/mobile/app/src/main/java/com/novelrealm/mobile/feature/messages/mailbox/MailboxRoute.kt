package com.novelrealm.mobile.feature.messages.mailbox

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import kotlinx.serialization.Serializable

/** [folder] names the filter the mailbox opens on: « Inbox », « Requests » or « Archived ». */
@Serializable
data class MailboxRoute(val folder: String = "Inbox") : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.Mailbox
}

data class MailboxNavigation(
    val onBack: () -> Unit,
    val onOpen: (Long) -> Unit,
    val onCompose: () -> Unit,
    val onSettings: () -> Unit = {},
    val onMember: (Long) -> Unit = {},
)
