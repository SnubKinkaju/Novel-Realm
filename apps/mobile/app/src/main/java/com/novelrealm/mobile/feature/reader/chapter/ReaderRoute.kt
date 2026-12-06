package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerPanel
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import kotlinx.serialization.Serializable

/** No comment to reach: the reader opens as it would from the novel. */
const val NO_COMMENT = -1L

@Serializable
data class ReaderRoute(
    val novelId: Long,
    val chapterId: Long,
    /** The block to reach and highlight on opening, as a quote or a passage comment notification asks. */
    val block: Int = NO_BLOCK,
    val openComments: Boolean = false,
    val fromTop: Boolean = false,
    /**
     * The comment to show, highlighted, as a comment of a profile asks: in the thread of [block], or in the discussion
     * under the chapter with [openComments].
     */
    val commentId: Long = NO_COMMENT,
) {
    /** Whether [chapterId] is only looked at for one of its comments: opening it for that is not reading it. */
    fun visitsComment(chapterId: Long): Boolean = commentId != NO_COMMENT && chapterId == this.chapterId
}

data class ReaderNavigation(
    val onBack: () -> Unit,
    val onOpenUser: (Long) -> Unit = {},
    val onCreateCard: (CardSource) -> Unit = {},
    /** « Envoyer en message » for the chapter read: the root opens its sheet over the reader. */
    val onSendTo: (MessageShareResponse) -> Unit = {},
)

@NonRestartableComposable
@Composable
internal fun BoxScope.MessageGifPickerScreen(visible: Boolean, pick: (GifResponse) -> Unit, close: () -> Unit) {
    GifPickerPanel(visible, pick, close)
}

/** The route as the navigation stores it, its arguments named after its properties. */
internal fun SavedStateHandle.readerRoute(): ReaderRoute = ReaderRoute(
    novelId = get<Long>(ReaderRoute::novelId.name) ?: 0L,
    chapterId = get<Long>(ReaderRoute::chapterId.name) ?: 0L,
    block = get<Int>(ReaderRoute::block.name) ?: NO_BLOCK,
    fromTop = get<Boolean>(ReaderRoute::fromTop.name) ?: false,
    openComments = get<Boolean>(ReaderRoute::openComments.name) ?: false,
    commentId = get<Long>(ReaderRoute::commentId.name) ?: NO_COMMENT,
)
