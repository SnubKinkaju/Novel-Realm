package com.novelrealm.mobile.feature.messages.conversation

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.communitybook.CommunityChapter
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import kotlinx.serialization.Serializable

@Serializable
data class ConversationRoute(val conversationId: Long = 0, val memberId: Long = 0) : NavKey

data class ConversationNavigation(
    val onBack: () -> Unit,
    val onMember: (Long) -> Unit,
    val onNovel: (CommunityNovel) -> Unit,
    /** Opens a chapter, at the passage of a quote when it carries its `StoredAnchor`, placed by the reader. */
    val onChapter: (CommunityChapter) -> Unit,
    val onRead: (Long) -> Unit,
    val gifPicker: @Composable BoxScope.(Boolean, (GifResponse) -> Unit, () -> Unit) -> Unit,
    val quoteCard: @Composable (MessageShareResponse, Modifier) -> Unit,
    val onSettings: () -> Unit = {},
    val onPost: (Long) -> Unit = {},
    val onLeave: (Long) -> Unit = {},
    val onRequestViewed: (Long, Long) -> Unit = { _, _ -> },
)
