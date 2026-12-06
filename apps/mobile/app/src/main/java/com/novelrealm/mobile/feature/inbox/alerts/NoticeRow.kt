package com.novelrealm.mobile.feature.inbox.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCommand
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeRow
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeSpec
import com.novelrealm.mobile.core.designsystem.highlight.animateUnreadFill
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.core.ui.date.rememberDateFormatter
import com.novelrealm.mobile.core.ui.discussion.SpoilerGuard

/**
 * A notification as X and Bluesky lay them: who acted with the kind on the corner of the avatar, the names in bold,
 * the text acted on in one line or the spoiler line in its place, where and when, on a tinted row while it is unread.
 */
@Composable
internal fun NoticeRow(row: NoticeRowSpec, events: NoticeEvents, modifier: Modifier = Modifier) {
    val group = row.group
    val swipe = if (group.read) NrSwipeCommand("Marquer comme non lue", Icons.Outlined.RemoveDone, events.changeRead)
        else NrSwipeCommand("Marquer comme lue", Icons.Outlined.Done, events.changeRead)
    val fill = animateUnreadFill(!group.read)

    NrSwipeRow(NrSwipeSpec(group.lead.id, end = swipe), modifier) {
        Row(Modifier.fillMaxWidth().background(fill)
            .semantics { if (!group.read) stateDescription = "Non lue" }
            .clickable(role = Role.Button, onClick = events.open)
            .padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
            horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            NoticeLeading(group, row.cover, events, ring = fill)
            NoticeText(row, events, Modifier.weight(1f))
        }
    }
}

/** A row as the list shows it: its notifications, the cover of their novel, and whether a request is being answered. */
internal data class NoticeRowSpec(val group: NoticeGroup, val cover: String? = null, val answering: Boolean = false)

@Composable
private fun NoticeText(row: NoticeRowSpec, events: NoticeEvents, modifier: Modifier = Modifier) {
    val lead = row.group.lead
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val time = relativeTimeLabel(lead.createdAt, formatter = rememberDateFormatter())

    Column(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
            Text(headlineText(row.group.headline()), style = type.bodyMedium, color = colors.onSurface, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            NoticePreviewLine(lead, events.open)
            Text(lead.metaLine(time), style = type.labelMedium, color = colors.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }

        if (lead.kind == KIND_REQUEST) RequestAnswers(row.answering, events.answer)
    }
}

/** The text acted on, or « Spoiler masqué · Afficher » when it is beyond the reader or marked: opening is a choice. */
@Composable
private fun NoticePreviewLine(notice: SocialNoticeResponse, open: () -> Unit) {
    when (val preview = notice.preview()) {
        is NoticePreview.Text -> Text(preview.text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        NoticePreview.Masked -> SpoilerGuard(open) {}
        NoticePreview.None -> Unit
    }
}

@Composable
private fun RequestAnswers(answering: Boolean, answer: (Boolean) -> Unit) {
    Row(Modifier.padding(top = NrSpace.xs), horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        NrPillButton(NrPillSpec("Accepter", busy = answering, clickLabel = "Accepter la demande"), { answer(true) })
        NrPillButton(NrPillSpec("Refuser", NrPillStyle.Outlined, clickLabel = "Refuser la demande"),
            { if (!answering) answer(false) })
    }
}

internal fun headlineText(parts: List<HeadlinePart>): AnnotatedString = buildAnnotatedString {
    parts.forEach { part ->
        if (part.strong) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part.text) }
        else append(part.text)
    }
}
