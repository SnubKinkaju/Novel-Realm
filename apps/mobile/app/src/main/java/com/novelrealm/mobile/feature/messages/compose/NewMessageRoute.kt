package com.novelrealm.mobile.feature.messages.compose

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import kotlinx.serialization.Serializable

@Serializable
data object NewMessageRoute : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.NewMessage
}

/** [onOpen] opens the conversation with a member: its id when one exists, otherwise 0 and the member's id. */
data class NewMessageNavigation(val onBack: () -> Unit, val onOpen: (conversationId: Long, memberId: Long) -> Unit)
