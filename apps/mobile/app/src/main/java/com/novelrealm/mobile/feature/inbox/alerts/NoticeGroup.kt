package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.date.calendarDay
import java.time.ZoneId

internal const val KIND_REPLY = "COMMENT_REPLY"
internal const val KIND_MENTION = "MENTION"
internal const val KIND_REACTION = "REACTION"
internal const val KIND_FOLLOWER = "NEW_FOLLOWER"
internal const val KIND_REQUEST = "FOLLOW_REQUEST"
internal const val KIND_ACCEPTED = "FOLLOW_REQUEST_ACCEPTED"

/** The kinds whose place is a comment, opened in the reader. */
internal val COMMENT_KINDS = setOf(KIND_REPLY, KIND_MENTION, KIND_REACTION)

/**
 * One row of the inbox: a notification, or the notifications of one day that say the same thing, newest first, as
 * the reactions to one comment or the new followers.
 */
internal data class NoticeGroup(val notices: List<SocialNoticeResponse>) {
    val lead: SocialNoticeResponse get() = notices.first()
    val ids: Set<String> get() = notices.mapTo(LinkedHashSet()) { it.id }
    val read: Boolean get() = notices.all { it.read }

    val actors: List<AvatarIdentity> get() = notices.filter { it.actorId != null || !it.actorPseudo.isNullOrBlank() ||
        it.actorDeleted }
        .map { AvatarIdentity.of(it.actorId, it.actorPseudo, it.actorAvatarUrl, it.actorDeleted) }
        .distinctBy { it.userId ?: it.pseudo }

    /**
     * How many people surely acted: each one named once, however often they acted that day, or the reactors of the
     * largest server group, which names only the latest. The others it counts may be named by another notice of the
     * row, so they are never added up: the headline says fewer rather than people who do not exist.
     */
    val people: Int get() = maxOf(actors.size + notices.count {
        !it.actorDeleted && it.actorId == null && it.actorPseudo.isNullOrBlank()
    }, notices.maxOf { it.eventCount })
}

/** Groups [rows] in their order, each group standing where its newest notification stood. */
internal fun groupNotices(rows: List<SocialNoticeResponse>, zone: ZoneId): List<NoticeGroup> =
    rows.groupBy { groupKey(it, zone) ?: it.id }.values.map(::NoticeGroup)

private fun groupKey(row: SocialNoticeResponse, zone: ZoneId): String? {
    val day = calendarDay(row.createdAt, zone) ?: return null

    return when {
        row.kind == KIND_REACTION && row.commentId != null -> "reaction:${row.commentKind}:${row.commentId}:$day"
        row.kind == KIND_FOLLOWER -> "followers:$day"
        else -> null
    }
}
