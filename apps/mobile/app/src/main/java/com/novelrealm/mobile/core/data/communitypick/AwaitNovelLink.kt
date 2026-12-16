package com.novelrealm.mobile.core.data.communitypick

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** How long a community action waits for the link lane to report a novel, its site list completed first. */
val COMMUNITY_LINK_BUDGET: Duration = 30.seconds

/**
 * The server ids a community action on a novel of the phone sends (plan 2.11): the sync flushed first, so that the
 * server knows how far the member read, then the ids the link lane gave, or, when the novel or its chapter waits for
 * them, a link of the novel asked at once and awaited within [budget]. Null past it: the action waits for a retry.
 */
class AwaitNovelLink(
    private val picks: CommunityPickRepository,
    private val requestLink: suspend (novelId: Long) -> Unit,
    private val flush: suspend () -> Unit,
    private val budget: Duration = COMMUNITY_LINK_BUDGET,
) {

    suspend fun await(novelId: Long, chapterId: Long? = null): LinkedBook? {
        flush()

        picks.linkOf(novelId, chapterId)?.takeIf { it.covers(chapterId) }?.let { return it }

        requestLink(novelId)

        return withTimeoutOrNull(budget) {
            picks.subscribeLink(novelId, chapterId).first { it != null && it.covers(chapterId) }
        }
    }

    private fun LinkedBook.covers(chapterId: Long?): Boolean = chapterId == null || serverChapterId != null
}
