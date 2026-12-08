package com.novelrealm.mobile.core.ui.notification

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

private const val LARGEST_SHOWN_COUNT = 9L

/** What the shell hands the bar of every tab: the unread count and the way to the inbox. */
@Immutable
data class NotificationBellSpec(val unread: Long, val onOpen: () -> Unit)

/**
 * The last action of a tab's bar, as social apps place it. The shell hands [bell] to its tabs only, so a screen also
 * opened full screen, where it gives none, shows no bell there; it is read here, so a new count redraws the bell alone.
 */
@Composable
fun NotificationBell(bell: () -> NotificationBellSpec?, modifier: Modifier = Modifier) {
    val spec = bell() ?: return

    NotificationBell(spec, modifier)
}

@Composable
fun NotificationBell(bell: NotificationBellSpec, modifier: Modifier = Modifier) {
    val unread = bell.unread
    val description = bellDescription(unread)

    IconButton(bell.onOpen, modifier.semantics { contentDescription = description }) {
        BadgedBox(badge = { badgeLabel(unread)?.let { Badge { Text(it) } } }, Modifier.clearAndSetSemantics {}) {
            Icon(if (unread > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications, null)
        }
    }
}

internal fun badgeLabel(unread: Long): String? = when {
    unread <= 0 -> null
    unread > LARGEST_SHOWN_COUNT -> "$LARGEST_SHOWN_COUNT+"
    else -> unread.toString()
}

internal fun bellDescription(unread: Long): String = when {
    unread <= 0 -> "Notifications"
    unread == 1L -> "Notifications, 1 non lue"
    else -> "Notifications, $unread non lues"
}
