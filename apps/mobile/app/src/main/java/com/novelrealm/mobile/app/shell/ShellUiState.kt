package com.novelrealm.mobile.app.shell

/**
 * The count of the bell, the conversations with unread messages, and the signed-in member whose avatar is the icon of
 * the Profil tab.
 */
data class ShellUiState(
    val unreadCount: Long = 0L,
    val accountId: Long? = null,
    val pseudo: String? = null,
    val avatarUrl: String? = null,
    val messageUnread: Long = 0L,
)
