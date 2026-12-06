package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.live.ChapterLiveRepository
import com.novelrealm.mobile.core.data.notification.NotificationRepository

internal class DiscussionUpdatesRepository(private val live: ChapterLiveRepository,
    private val notifications: NotificationRepository) {
    fun changes(chapterId: Long) = live.changes(chapterId)

    suspend fun markSeen(kind: SourceKind, id: Long) = notifications.markCommentRead(kind, id)
}
