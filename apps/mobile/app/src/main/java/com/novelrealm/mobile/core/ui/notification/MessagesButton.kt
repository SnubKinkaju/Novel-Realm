package com.novelrealm.mobile.core.ui.notification

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve

private const val LARGEST_SHOWN_COUNT = 99L

/**
 * The envelope of the Fil's bar, badged with the conversations that have unread messages, as the bell is. The shell
 * hands [unread] next to the bell; it is read here, so a new count redraws the envelope alone.
 */
@Composable
fun MessagesButton(unread: () -> Long, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val count = unread()
    val description = messagesDescription(count).resolve()

    IconButton(onOpen, modifier.semantics { contentDescription = description }) {
        BadgedBox(badge = { messagesBadge(count)?.let { Badge { Text(it) } } }, Modifier.clearAndSetSemantics {}) {
            Icon(if (count > 0) Icons.Filled.Email else Icons.Outlined.Email, null)
        }
    }
}

internal fun messagesBadge(unread: Long): String? = when {
    unread <= 0 -> null
    unread > LARGEST_SHOWN_COUNT -> "$LARGEST_SHOWN_COUNT+"
    else -> unread.toString()
}

internal fun messagesDescription(unread: Long): UiText =
    if (unread <= 0) UiText.Resource(R.string.ui_messages_title)
    else UiText.Plural(R.plurals.ui_messages_unread_count, unread.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        listOf(unread))
