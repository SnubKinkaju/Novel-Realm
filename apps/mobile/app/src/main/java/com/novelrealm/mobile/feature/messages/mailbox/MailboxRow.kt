package com.novelrealm.mobile.feature.messages.mailbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.mobile.core.data.messages.Mailbox
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCommand
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeRow
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeSpec
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.focusmenu.NrFocusMenu
import com.novelrealm.mobile.core.designsystem.focusmenu.NrFocusMenuSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.chatListTime
import com.novelrealm.mobile.feature.messages.preview.avatar
import com.novelrealm.mobile.feature.messages.preview.previewLine
import com.novelrealm.mobile.feature.messages.preview.ownPrefix
import com.novelrealm.mobile.feature.messages.preview.sharedTitle

private const val MAX_COUNT = 99
private val RowHeight = 76.dp

internal data class MailboxRowSpec(val chat: DirectConversationResponse, val folder: Mailbox, val day: LocalDay,
    val typing: Boolean = false, val answering: Boolean = false)

internal data class MailboxRowEvents(
    val open: () -> Unit,
    val change: (MailboxCommand) -> Unit,
    val markRead: () -> Unit,
    val profile: () -> Unit,
    val delete: () -> Unit,
    val answer: (Boolean) -> Unit,
    val report: () -> Unit,
    val block: () -> Unit,
)

/** A conversation of a list: a swipe mutes or archives, a long press lifts it with its actions. */
@Composable
internal fun MailboxRow(row: MailboxRowSpec, events: MailboxRowEvents, modifier: Modifier = Modifier) {
    var menu by remember(row.chat.id) { mutableStateOf(false) }
    val chat = row.chat
    val mute = MailboxCommand.Mute
    val archive = MailboxCommand.Archive
    val swipes = row.folder != Mailbox.Requests

    NrSwipeRow(NrSwipeSpec(chat.id,
        start = NrSwipeCommand(mute.label(chat), if (chat.muted) Icons.Outlined.Notifications
            else Icons.Outlined.NotificationsOff) { events.change(mute) },
        end = NrSwipeCommand(archive.label(chat), if (chat.archived) Icons.Outlined.Unarchive
            else Icons.Outlined.Archive) { events.change(archive) },
        enabled = swipes, hasActionMenu = true), modifier) {
        NrFocusMenu(NrFocusMenuSpec(menu, rowActions(row, events)), { menu = false }) {
            RowBody(row, Modifier.nrPress(NrPressActions("Ouvrir", events.open, "Actions") { menu = true }))
        }
    }
}

@Composable
private fun RowBody(row: MailboxRowSpec, modifier: Modifier = Modifier) {
    val chat = row.chat
    val time = chat.lastMessage?.let { chatListTime(it.createdAt, row.day) }.orEmpty()

    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).then(modifier)
        .heightIn(min = RowHeight).padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        UserAvatar(chat.member.avatar(), NrAvatarSize.chat)

        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = rowDescription(row, time) },
            verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            NameLine(chat, time)
            PreviewLine(row)
        }
    }
}

/** The name, a pin when the conversation is pinned, and the time at the end, in the accent while it waits. */
@Composable
private fun NameLine(chat: DirectConversationResponse, time: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        PinnedName(chat)

        if (time.isNotEmpty()) RowTime(time, loud = chat.unreadCount > 0 && !chat.muted)
    }
}

@Composable
private fun RowScope.PinnedName(chat: DirectConversationResponse) {
    val colors = MaterialTheme.colorScheme

    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs),
        verticalAlignment = Alignment.CenterVertically) {
        Text(chat.member.pseudo, Modifier.weight(1f, fill = false), colors.onSurface, maxLines = 1,
            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (chat.unreadCount > 0) FontWeight.Bold else FontWeight.Medium)

        if (chat.pinned) Icon(Icons.Outlined.PushPin, null, Modifier.size(NrSize.iconMeta), colors.onSurfaceVariant)
    }
}

@Composable
private fun RowTime(time: String, loud: Boolean) {
    val colors = MaterialTheme.colorScheme

    Text(time, color = if (loud) colors.primary else colors.onSurfaceVariant, maxLines = 1,
        style = MaterialTheme.typography.labelMedium, fontWeight = if (loud) FontWeight.Medium else FontWeight.Normal)
}

/** The last message, or what a shared novel is called after a book; the unread count or the muted bell at the end. */
@Composable
private fun PreviewLine(row: MailboxRowSpec) {
    val chat = row.chat
    val colors = MaterialTheme.colorScheme
    val unread = chat.unreadCount > 0
    val ink = if (unread) colors.onSurface else colors.onSurfaceVariant
    val shared = chat.sharedTitle()

    Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(NrSpace.xs + NrSpace.hair),
            verticalAlignment = Alignment.CenterVertically) {
            when {
                row.typing -> PreviewText("écrit…", colors.primary)
                shared != null -> {
                    chat.ownPrefix().takeIf { it.isNotEmpty() }?.let {
                        PreviewText(it.trimEnd(), ink, weighted = false)
                    }

                    Icon(Icons.AutoMirrored.Outlined.MenuBook, null, Modifier.size(NrSize.iconMeta), ink)
                    PreviewText(shared, ink)
                }
                else -> PreviewText(chat.previewLine(), ink)
            }
        }

        UnreadMark(row)
    }
}

@Composable
private fun RowScope.PreviewText(text: String, ink: Color, weighted: Boolean = true) {
    Text(text, if (weighted) Modifier.weight(1f, fill = false) else Modifier, ink, maxLines = 1,
        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
}

/** A request shows a dot; a conversation its count, in the accent or grey with a crossed bell when muted. */
@Composable
private fun UnreadMark(row: MailboxRowSpec) {
    val chat = row.chat
    val colors = MaterialTheme.colorScheme

    if (chat.muted) Icon(Icons.Outlined.NotificationsOff, null, Modifier.size(NrSize.iconMeta), colors.onSurfaceVariant)

    when {
        chat.unreadCount <= 0 -> Unit
        row.folder == Mailbox.Requests -> NrBadge(NrBadgeSpec.Dot())
        else -> CountPill(chat.unreadCount, chat.muted)
    }
}

@Composable
private fun CountPill(count: Long, muted: Boolean) {
    val colors = MaterialTheme.colorScheme

    Box(Modifier.sizeIn(minWidth = NrSize.iconInline, minHeight = NrSize.iconInline).clip(NrShape.pill)
        .background(if (muted) colors.outlineVariant else colors.primary)
        .padding(horizontal = NrSpace.sm - NrSpace.hair), contentAlignment = Alignment.Center) {
        Text(if (count > MAX_COUNT) "$MAX_COUNT+" else count.toString(), color = if (muted) colors.onSurface
            else colors.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
            maxLines = 1)
    }
}

private fun rowDescription(row: MailboxRowSpec, time: String): String {
    val chat = row.chat
    val unread = when {
        chat.unreadCount <= 0 -> null
        row.folder == Mailbox.Requests -> "non lu"
        chat.unreadCount == 1L -> "1 message non lu"
        else -> "${chat.unreadCount} messages non lus"
    }

    val parts = listOfNotNull(chat.member.pseudo, unread, time.ifEmpty { null },
        if (row.typing) "écrit" else chat.previewLine().ifEmpty { null }, "épinglée".takeIf { chat.pinned },
        "en sourdine".takeIf { chat.muted })

    return parts.joinToString(", ")
}

/** The long press of a row: each action only where it applies, none asking for a confirmation. */
private fun rowActions(row: MailboxRowSpec, events: MailboxRowEvents): List<NrMenuItemSpec> {
    val chat = row.chat

    if (row.folder == Mailbox.Requests) return listOf(
        NrMenuItemSpec("Accepter", { events.answer(true) }, Icons.Outlined.Check),
        NrMenuItemSpec("Refuser", { events.answer(false) }, Icons.Outlined.Close),
        NrMenuItemSpec("Signaler", events.report, Icons.Outlined.OutlinedFlag),
        NrMenuItemSpec("Bloquer", events.block, Icons.Outlined.Block, destructive = true),
    )

    return listOfNotNull(
        NrMenuItemSpec("Marquer comme lu", events.markRead, Icons.Outlined.DoneAll).takeIf { chat.unreadCount > 0 },
        NrMenuItemSpec(MailboxCommand.Pin.label(chat), { events.change(MailboxCommand.Pin) }, Icons.Outlined.PushPin),
        NrMenuItemSpec(MailboxCommand.Mute.label(chat), { events.change(MailboxCommand.Mute) },
            if (chat.muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff),
        NrMenuItemSpec(MailboxCommand.Archive.label(chat), { events.change(MailboxCommand.Archive) },
            if (chat.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive),
        NrMenuItemSpec("Voir le profil", events.profile, Icons.Outlined.Person),
        NrMenuItemSpec("Supprimer la conversation", events.delete, Icons.Outlined.DeleteOutline, destructive = true),
    )
}
