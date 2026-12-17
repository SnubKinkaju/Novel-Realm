package com.novelrealm.mobile.app.shell

/**
 * The count of the bell, the conversations with unread messages, the signed-in member whose avatar is the icon of
 * the Profile tab and the number of new chapters shown on the Recents badge.
 */
data class ShellUiState(
    val unreadCount: Long = 0L,
    val accountId: Long? = null,
    val pseudo: String? = null,
    val avatarUrl: String? = null,
    val messageUnread: Long = 0L,
    val newUpdates: Long = 0L,
)

/** The number on [tab]: the new chapters on « Récents », which holds Mihon's Updates; no other tab counts. */
internal fun badgeCount(tab: TopLevelDestination, style: ShellBarStyle): Long =
    if (tab == TopLevelDestination.Recents) style.updates.coerceAtLeast(0L) else 0L
