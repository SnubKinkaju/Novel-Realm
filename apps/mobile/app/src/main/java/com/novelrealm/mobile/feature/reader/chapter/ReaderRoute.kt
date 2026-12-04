package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import kotlinx.serialization.Serializable

@Serializable
data class ReaderRoute(
    val novelId: Long,
    val chapterId: Long,
    /** The block to reach and highlight on opening, as a quote or a passage comment notification asks. */
    val block: Int = NO_BLOCK,
    /** Scrolls to the chapter discussion on opening, as a chapter comment notification asks. */
    val openComments: Boolean = false,
)

data class ReaderNavigation(
    val onBack: () -> Unit,
    val onOpenUser: (Long) -> Unit = {},
)

/** The route as the navigation stores it, its arguments named after its properties. */
internal fun SavedStateHandle.readerRoute(): ReaderRoute = ReaderRoute(
    novelId = get<Long>(ReaderRoute::novelId.name) ?: 0L,
    chapterId = get<Long>(ReaderRoute::chapterId.name) ?: 0L,
    block = get<Int>(ReaderRoute::block.name) ?: NO_BLOCK,
    openComments = get<Boolean>(ReaderRoute::openComments.name) ?: false,
)
