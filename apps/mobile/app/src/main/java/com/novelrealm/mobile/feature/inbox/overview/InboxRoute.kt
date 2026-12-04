package com.novelrealm.mobile.feature.inbox.overview

import kotlinx.serialization.Serializable

@Serializable
data object InboxRoute

/**
 * [onOpenChapter] opens the reader at the passage `blockIndex` when it is not negative, and on the chapter discussion
 * when `openComments` is true.
 */
data class InboxNavigation(
    val onBack: () -> Unit,
    val onOpenChapter: (novelId: Long, chapterId: Long, blockIndex: Int, openComments: Boolean) -> Unit,
)
