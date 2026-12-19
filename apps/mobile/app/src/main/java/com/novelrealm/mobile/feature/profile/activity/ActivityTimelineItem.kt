package com.novelrealm.mobile.feature.profile.activity

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.veil.NrVeilReason
import com.novelrealm.mobile.core.ui.activity.PostBookCard
import com.novelrealm.mobile.core.ui.activity.PostDeletionLabel
import com.novelrealm.mobile.core.ui.activity.PostVeil
import com.novelrealm.mobile.core.ui.activity.SpoilerStatus
import com.novelrealm.mobile.core.ui.activity.bookCard
import com.novelrealm.mobile.core.ui.activity.postVeil
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel

private const val COLLAPSED_LINES = 6

/** What an item of the timeline does: open the publication, open its novel, reveal it. */
internal data class TimelineEvents(val onOpen: () -> Unit, val onNovel: () -> Unit, val onReveal: () -> Unit)

/** How an item sits in the timeline, and the state of its veil. */
internal data class TimelinePlace(val span: RailSpan, val spoiler: SpoilerStatus)

/** A review or a reading recap on the timeline of a profile. */
@Composable
internal fun ActivityTimelineItem(post: SocialPostResponse, place: TimelinePlace, events: TimelineEvents,
    modifier: Modifier = Modifier) {
    var revealed by rememberSaveable(post.id, post.spoiler) { mutableStateOf(false) }
    val veil = post.postVeil(revealed)
    val reveal: () -> Unit = {
        revealed = true

        if (post.spoilerHidden) events.onReveal()
    }

    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(onClick = events.onOpen)
        .padding(start = NrSpace.sm, end = NrSpace.lg)) {
        ActivityRail(post.kindIcon, place.span)
        Column(Modifier.weight(1f).padding(start = NrSpace.md, top = NrSpace.sm, bottom = NrSpace.xl),
            verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
            val publication = stringResource(post.kindLabel)
            val relativeTime = relativeTimeLabel(post.publishedAt).resolve()
            Muted { NrText(NrTextRole.Meta, "$publication · $relativeTime") }

            TimelinePublication(post, veil, reveal, place.spoiler)
            post.bookCard()?.let { PostBookCard(it, post.content?.rating, events.onNovel) }

            if (veil == null) Reception(post)
        }
    }
}

@Composable
private fun TimelinePublication(post: SocialPostResponse, veil: NrVeilReason?, reveal: () -> Unit,
    spoiler: SpoilerStatus) {
    if (veil != null) {
        PostVeil(veil, reveal)
        spoiler.error?.let { NrText(NrTextRole.Secondary, it) }
    } else {
        post.words?.let { ExpandableBody(it) }

        if (post.attachmentDeleted) PostDeletionLabel(post)
    }
}

/** The text of the publication, cut after a few lines; a tap on it shows the rest, in place. */
@Composable
private fun ExpandableBody(body: String) {
    var expanded by rememberSaveable(body) { mutableStateOf(false) }

    NrText(NrTextRole.Body, body, Modifier.animateContentSize().clickable { expanded = !expanded },
        NrTextOptions(maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis))
}

/** The hearts and the replies the publication received; nothing when it received none. */
@Composable
private fun Reception(post: SocialPostResponse) {
    if (post.reactionCount == 0L && post.replyCount == 0L) return

    Muted {
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
            if (post.reactionCount > 0) Counter(Icons.Outlined.FavoriteBorder, post.reactionCount,
                R.plurals.profile_like_count)

            if (post.replyCount > 0) Counter(Icons.Outlined.ChatBubbleOutline, post.replyCount,
                R.plurals.profile_reply_count)
        }
    }
}

@Composable
private fun Counter(icon: ImageVector, count: Long, @androidx.annotation.PluralsRes label: Int) {
    val description = pluralStringResource(label, count.toInt(), count.toInt())
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        NrIcon(NrIconSpec(icon, description), Modifier.size(NrSize.iconMeta))
        NrText(NrTextRole.Meta, count.toString())
    }
}

@Composable
internal fun Muted(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant, content = content)

private val SocialPostResponse.kindLabel: Int get() = when {
    attachmentDeleted -> R.string.profile_activity_publication_label
    kind == SocialPostKind.REVIEW -> R.string.profile_activity_review_label
    kind == SocialPostKind.QUOTE -> R.string.profile_activity_quote_label
    else -> R.string.profile_activity_publication_label
}

private val SocialPostResponse.kindIcon: ImageVector get() =
    if (kind == SocialPostKind.REVIEW && !attachmentDeleted) Icons.Outlined.RateReview else Icons.Outlined.AutoStories

/** The words of a post on the timeline: the author's, then the text of their review. */
private val SocialPostResponse.words: String?
    get() = listOfNotNull(content?.text, content?.reviewText).filter { it.isNotBlank() }.joinToString("\n\n")
        .ifBlank { null }
