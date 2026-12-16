package com.novelrealm.mobile.app.shell

import androidx.annotation.StringRes

/**
 * The count of the bell, the conversations with unread messages, the signed-in member whose avatar is the icon of
 * the Profil tab, the toast a start of the library update shows until the screen showed it, and the new chapters the
 * badge of the Recents tab counts.
 */
data class ShellUiState(
    val unreadCount: Long = 0L,
    val accountId: Long? = null,
    val pseudo: String? = null,
    val avatarUrl: String? = null,
    val messageUnread: Long = 0L,
    val updateToast: UpdateToast? = null,
    val newUpdates: Long = 0L,
)

/** Mihon's toast of a start of the library update: [message] says what it updates, or that one already runs. */
data class UpdateToast(val id: Long, @param:StringRes val message: Int)

/** The number on [tab]: the new chapters on « Récents », which holds Mihon's Updates; no other tab counts. */
internal fun badgeCount(tab: TopLevelDestination, style: ShellBarStyle): Long =
    if (tab == TopLevelDestination.Recents) style.updates.coerceAtLeast(0L) else 0L
