package com.novelrealm.mobile.feature.messages.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.novelrealm.client.model.DeliveryStatus
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrCompactControl
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.shape.NrClusterPosition
import com.novelrealm.mobile.core.designsystem.shape.nrBubbleShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.typing.NrTypingDots
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.chatDividerLabel
import com.novelrealm.mobile.feature.messages.bubble.clusterPositions
import com.novelrealm.mobile.feature.messages.bubble.needsDivider
import com.novelrealm.mobile.feature.messages.conversation.ConversationUiState
import java.time.ZoneId
import java.util.UUID

internal fun DirectMessageResponse.rowKey(): String = clientId?.toString() ?: "message-$id"

/** Where a message of yours stands: on its way, waiting to go again on its own, refused, or sent and maybe seen. */
internal enum class SendStatus { Sending, Waiting, Failed, Sent }

/** One line of the timeline, which the reversed list draws newest first. */
internal sealed interface TimelineItem {
    val key: String

    data class Message(val message: DirectMessageResponse, val mine: Boolean, val position: NrClusterPosition,
        val send: SendStatus = SendStatus.Sent, val newCluster: Boolean = true) : TimelineItem {
        override val key = message.rowKey()
    }

    data class Divider(val at: String?, val before: String) : TimelineItem {
        override val key = "divider-$before"
    }

    data class Status(val text: UiText, val send: SendStatus, val clientId: String?) : TimelineItem {
        override val key = "status"
    }

    data object Typing : TimelineItem {
        override val key = "typing"
    }

    data object Older : TimelineItem {
        override val key = "older"
    }

    data object Start : TimelineItem {
        override val key = "start"
    }
}

/** What the timeline is built from: the messages in chronological order, the pending ones last. */
internal data class TimelineInput(val messages: List<DirectMessageResponse>, val peerId: Long,
    val sends: Map<String, SendStatus> = emptyMap(), val typing: Boolean = false, val hasOlder: Boolean = false)

/** The items of the timeline, newest first: typing, the status line, messages with their dividers, then the top. */
internal fun timelineItems(input: TimelineInput, zone: ZoneId): List<TimelineItem> {
    val messages = input.messages
    val positions = clusterPositions(messages, zone)
    val chronological = buildList {
        add(if (input.hasOlder) TimelineItem.Older else TimelineItem.Start)
        messages.forEachIndexed { index, message ->
            if (needsDivider(messages.getOrNull(index - 1), message, zone)) {
                add(TimelineItem.Divider(message.createdAt, message.rowKey()))
            }

            val position = positions[index]
            add(TimelineItem.Message(message, message.senderId != input.peerId, position,
                input.sends[message.rowKey()] ?: SendStatus.Sent,
                position == NrClusterPosition.Single || position == NrClusterPosition.First))
        }

        statusLine(input)?.let(::add)

        if (input.typing) add(TimelineItem.Typing)
    }

    return chronological.asReversed()
}

/** The line under your newest message, only when it is the newest of all. */
private fun statusLine(input: TimelineInput): TimelineItem.Status? {
    val newest = input.messages.lastOrNull()?.takeIf { it.senderId != input.peerId } ?: return null
    val send = input.sends[newest.rowKey()] ?: SendStatus.Sent
    val text = when (send) {
        SendStatus.Sending -> UiText.Resource(R.string.messages_status_sending)
        SendStatus.Waiting -> UiText.Resource(R.string.messages_status_waiting)
        SendStatus.Failed -> UiText.Resource(R.string.messages_status_failed)
        SendStatus.Sent -> UiText.Resource(if (newest.status == DeliveryStatus.SEEN) R.string.messages_status_seen
            else R.string.messages_status_sent)
    }

    return TimelineItem.Status(text, send, newest.clientId?.toString())
}

@Composable
internal fun TimeDivider(at: String?, day: LocalDay, modifier: Modifier = Modifier) {
    NrText(NrTextRole.Meta, chatDividerLabel(at, day).resolve(),
        modifier.fillMaxWidth().padding(top = NrSpace.lg, bottom = NrSpace.sm),
        NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center))
}

/** « Envoi… », « Envoyé », « Vu », or the failures, of which « Non envoyé · Réessayer » is a button. */
@Composable
internal fun StatusLine(item: TimelineItem.Status, retry: (UUID) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val failed = item.send == SendStatus.Failed
    val key = item.clientId?.let(UUID::fromString)
    val retryLabel = stringResource(R.string.common_retry)
    val tap = if (failed && key != null) Modifier.heightIn(min = NrSize.touch).clickable(onClickLabel = retryLabel) {
        retry(key)
    } else Modifier

    Box(modifier.fillMaxWidth().then(tap).padding(horizontal = NrSpace.lg)
        .semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.CenterEnd) {
        NrText(NrTextRole.Meta, item.text.resolve(), Modifier.padding(top = NrSpace.xs),
            NrTextOptions(color = if (failed) colors.error else colors.onSurfaceVariant))
    }
}

/** The other member typing, as a bubble of their side with the three dots. */
@Composable
internal fun TypingBubble(pseudo: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.messages_typing_accessibility_description, pseudo)

    Box(modifier.fillMaxWidth().padding(start = NrSpace.lg, top = NrSpace.md).semantics {
        contentDescription = description
        liveRegion = LiveRegionMode.Polite
    }) {
        Box(Modifier.height(NrCompactControl).clip(nrBubbleShape(NrClusterPosition.Single, false))
            .background(colors.surfaceVariant).padding(horizontal = NrSpace.md), contentAlignment = Alignment.Center) {
            NrTypingDots()
        }
    }
}

/** Older messages load by themselves; a failure leaves the reason and « Réessayer ». */
@Composable
internal fun OlderLoader(state: ConversationUiState, retry: () -> Unit, modifier: Modifier = Modifier) {
    if (state.olderFailed) NrPageError(stringResource(R.string.messages_older_load_failure_message), retry, modifier)
    else NrLoadingFooter(modifier)
}
