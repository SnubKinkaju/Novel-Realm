package com.novelrealm.mobile.core.ui.notification

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.outlined.Email
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.badge.NrBadgedIconSpec
import com.novelrealm.mobile.core.designsystem.badge.NrBadgedIconButton
import com.novelrealm.mobile.core.designsystem.badge.display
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
    val icon = if (count > 0) Icons.Filled.Email else Icons.Outlined.Email

    NrBadgedIconButton(NrBadgedIconSpec(icon, description, messagesBadge(count)), onOpen, modifier)
}

internal fun messagesBadge(unread: Long): String? = NrBadgeSpec.Count(unread, LARGEST_SHOWN_COUNT).display()

internal fun messagesDescription(unread: Long): UiText =
    if (unread <= 0) UiText.Resource(R.string.ui_messages_title)
    else UiText.Plural(R.plurals.ui_messages_unread_count, unread.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        listOf(unread))
