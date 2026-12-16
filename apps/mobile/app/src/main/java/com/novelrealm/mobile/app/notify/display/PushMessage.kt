package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.communitybook.CommunityRefs

/**
 * A notification as the phone shows it, from the data of a push or from the server on a catch-up. The push carries
 * the pseudo of the actor and the title of the novel, never the excerpt, which stays on the server.
 */
data class PushMessage(
    val seq: Long,
    val type: NotificationType,
    val actorPseudo: String?,
    val novelTitle: String?,
    val chapterNumber: Int?,
    /** The reactions grouped on the message, or the chapters of an ingestion run; 1 for the other kinds. */
    val eventCount: Int,
    val target: PushTarget,
)

/** The data of a push, every value a string; null when it lacks what every notification has. */
fun pushMessageOf(data: Map<String, String>): PushMessage? {
    val notificationId = data["notificationId"]?.toLongOrNull()
    val seq = data["seq"]?.toLongOrNull()

    if (notificationId == null || seq == null) return null

    val type = NotificationType.decode(data["type"]) ?: NotificationType.UNKNOWN_DEFAULT_OPEN_API
    val place = PushPlace(
        novelId = data["novelId"]?.toLongOrNull(),
        chapterId = data["chapterId"]?.toLongOrNull(),
        commentKind = SourceKind.decode(data["commentKind"]),
        blockIndex = data["blockIndex"]?.toIntOrNull(),
        commentId = data["commentId"]?.toLongOrNull(),
        novelRef = data["novelRef"]?.takeIf { it.isNotBlank() },
        chapterRef = data["chapterRef"]?.takeIf { it.isNotBlank() },
    )

    return PushMessage(
        seq = seq,
        type = type,
        actorPseudo = data["actorPseudo"]?.takeIf { it.isNotBlank() },
        novelTitle = data["novelTitle"]?.takeIf { it.isNotBlank() },
        chapterNumber = data["chapterNumber"]?.toIntOrNull(),
        eventCount = data["eventCount"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        target = targetOf(notificationId, place),
    )
}

/** A notification the catch-up read from the server, shown as its push would have been. */
fun pushMessageOf(notification: NotificationResponse): PushMessage {
    val place = PushPlace(
        novelId = notification.novelId,
        chapterId = notification.chapterId,
        commentKind = notification.commentKind,
        blockIndex = notification.blockIndex,
        commentId = notification.commentId,
        novelRef = CommunityRefs.encode(notification.novelRef),
        chapterRef = CommunityRefs.encode(notification.chapterRef),
    )

    return PushMessage(
        seq = notification.seq,
        type = notification.type,
        actorPseudo = notification.actorPseudo?.takeIf { it.isNotBlank() },
        novelTitle = notification.novelTitle?.takeIf { it.isNotBlank() },
        chapterNumber = notification.chapterNumber,
        eventCount = notification.eventCount.coerceAtLeast(1),
        target = targetOf(notification.id, place),
    )
}
