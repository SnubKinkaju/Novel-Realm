package com.novelrealm.mobile.feature.inbox.alerts

/**
 * What a row does: open its place, toggle its read state, open the profile of its avatar,
 * and answer a follow request, [answer] taking true to accept.
 */
internal data class NoticeEvents(
    val open: () -> Unit,
    val changeRead: () -> Unit,
    val openMember: (Long) -> Unit = {},
    val answer: (Boolean) -> Unit = {},
)
