package com.novelrealm.mobile.feature.inbox.overview

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.feature.inbox.feed.ChapterDestination
import kotlinx.serialization.Serializable

@Serializable
data object InboxRoute : NavKey

data class InboxNavigation(
    val onBack: () -> Unit,
    val onOpenChapter: (ChapterDestination) -> Unit,
    val onOpenMember: (Long) -> Unit,
    /** The followers of the signed-in reader, named by their id, as a row of several new followers opens them. */
    val onOpenFollowers: (viewerId: Long, fresh: Int) -> Unit,
    val onOpenNovel: (Long) -> Unit,
)
