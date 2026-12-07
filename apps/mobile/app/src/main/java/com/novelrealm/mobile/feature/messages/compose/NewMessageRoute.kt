package com.novelrealm.mobile.feature.messages.compose

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object NewMessageRoute : NavKey

/** [onOpen] opens the conversation with a member: its id when one exists, otherwise 0 and the member's id. */
data class NewMessageNavigation(val onBack: () -> Unit, val onOpen: (conversationId: Long, memberId: Long) -> Unit)
