package com.novelrealm.mobile.feature.inbox.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.feature.inbox.feed.EmptyFeedText
import com.novelrealm.mobile.feature.inbox.feed.FeedHeader
import com.novelrealm.mobile.feature.inbox.feed.FeedList
import com.novelrealm.mobile.feature.inbox.feed.FeedPage
import com.novelrealm.mobile.feature.inbox.feed.FeedSpec
import com.novelrealm.mobile.feature.inbox.feed.FilterPill
import com.novelrealm.mobile.feature.inbox.feed.HeaderAction
import com.novelrealm.mobile.feature.inbox.feed.InboxCard
import com.novelrealm.mobile.feature.inbox.feed.MetaLine
import com.novelrealm.mobile.feature.inbox.feed.QuoteRail
import com.novelrealm.mobile.feature.inbox.feed.metaText
import com.novelrealm.mobile.feature.inbox.overview.InboxAction
import com.novelrealm.mobile.feature.inbox.overview.InboxUiState

private const val UNKNOWN_ACTOR = "Quelqu'un"
private const val UNKNOWN_INITIAL = "?"
private const val VERB_ALPHA = 0.85f

private val AvatarSize = 44.dp
private val StampSize = 19.dp
private val StampRing = 1.5.dp
private val StampIconSize = 11.dp
private val UnreadDotSize = 8.dp

private val AllReadText = EmptyFeedText(
    icon = Icons.Outlined.NotificationsNone,
    title = "Tout est lu",
    subtitle = "Aucune notification non lue.",
)

private val NothingYetText = EmptyFeedText(
    icon = Icons.Outlined.NotificationsNone,
    title = "Rien pour l'instant",
    subtitle = "Les réponses à tes commentaires et les mentions de ton pseudo arriveront ici.",
)

/** The verb is in the present, "te mentionne", which agrees with everyone where the past would choose a gender. */
private enum class AlertKind(val verb: String, val icon: ImageVector) {
    MENTION(" te mentionne", Icons.Filled.AlternateEmail),
    NEW_CHAPTER(" a publié un chapitre", Icons.Filled.NewReleases),
    REPLY(" a répondu à ton message", Icons.AutoMirrored.Filled.Reply),

    // A kind a newer server sends that this version of the app does not know yet: the card still shows, plainly.
    OTHER(" a réagi", Icons.Outlined.NotificationsNone),
    ;

    companion object {
        fun of(type: NotificationType): AlertKind = when (type) {
            NotificationType.MENTION -> MENTION
            NotificationType.NEW_CHAPTER -> NEW_CHAPTER
            NotificationType.COMMENT_REPLY -> REPLY
            NotificationType.UNKNOWN_DEFAULT_OPEN_API -> OTHER
        }
    }
}

/**
 * The "Reçues" tab: the replies to the comments of the user and the mentions of their pseudo, the most recent first.
 * A card answers who (the avatar, stamped with the kind of event), what (the sentence, then the excerpt quoted), and
 * where (novel · chapter · when), in that order.
 */
@Composable
internal fun AlertList(
    uiState: InboxUiState,
    onAction: (InboxAction) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        FeedHeader(
            start = {
                FilterPill(label = "Toutes", selected = !uiState.unreadOnly) {
                    onAction(InboxAction.ShowUnreadOnly(false))
                }

                Spacer(Modifier.width(8.dp))
                FilterPill(label = "Non lues", selected = uiState.unreadOnly) {
                    onAction(InboxAction.ShowUnreadOnly(true))
                }
            },
            end = {
                if (uiState.unreadCount > 0) {
                    HeaderAction(label = "Tout lire", onClick = { onAction(InboxAction.MarkAllRead) })
                }
            },
        )

        FeedList(
            page = FeedPage(
                items = uiState.notifications,
                isLoading = uiState.isLoading,
                error = uiState.error,
                isLoadingMore = uiState.isLoadingMore,
                endReached = uiState.endReached,
            ),
            spec = FeedSpec(
                key = { it.id },
                dateOf = { it.createdAt },
                empty = if (uiState.unreadOnly) AllReadText else NothingYetText,
                onRetry = { onAction(InboxAction.Retry) },
                onLoadMore = { onAction(InboxAction.LoadMore) },
            ),
            listState = listState,
        ) { notification ->
            AlertCard(notification = notification, onClick = { onAction(InboxAction.OpenNotification(notification)) })
        }
    }
}

@Composable
private fun AlertCard(notification: NotificationResponse, onClick: () -> Unit) {
    InboxCard(onClick = onClick, highlighted = !notification.read) {
        Row {
            ActorBadge(notification = notification)
            Spacer(Modifier.width(12.dp))
            AlertText(notification = notification, modifier = Modifier.weight(1f))

            if (!notification.read) {
                Spacer(Modifier.width(10.dp))
                UnreadDot()
            }
        }
    }
}

@Composable
private fun AlertText(notification: NotificationResponse, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Headline(notification = notification)

        val excerpt = notification.excerpt

        if (!excerpt.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            QuoteRail(text = excerpt)
        }

        Spacer(Modifier.height(8.dp))
        MetaLine(
            text = metaText(
                notification.novelTitle,
                notification.chapterNumber?.let { "Chap. $it" },
                relativeTimeLabel(notification.createdAt),
            ),
        )
    }
}

/** The tinted fill already marks an unread card, but only the dot stays visible in full sunlight. */
@Composable
private fun UnreadDot() {
    Box(
        modifier = Modifier
            .padding(top = 5.dp)
            .size(UnreadDotSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
    )
}

@Composable
private fun Headline(notification: NotificationResponse) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = notification.actorPseudo?.takeIf { it.isNotBlank() } ?: UNKNOWN_ACTOR,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
            text = AlertKind.of(notification.type).verb,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = VERB_ALPHA),
        )
    }
}

@Composable
private fun ActorBadge(notification: NotificationResponse) {
    Box {
        ActorAvatar(avatarUrl = notification.actorAvatarUrl, pseudo = notification.actorPseudo)
        KindStamp(kind = AlertKind.of(notification.type), modifier = Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun ActorAvatar(avatarUrl: String?, pseudo: String?) {
    val avatar = resolveImageUrl(avatarUrl)

    if (avatar != null) {
        AsyncImage(
            model = avatar,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(AvatarSize)
                .clip(CircleShape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(AvatarSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                text = pseudo.orEmpty().take(1).uppercase().ifBlank { UNKNOWN_INITIAL },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Ringed with the colour of the card: without the ring, the stamp melts into any dark avatar. */
@Composable
private fun KindStamp(kind: AlertKind, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(StampSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(StampRing)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
    ) {
        Icon(
            imageVector = kind.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(StampIconSize),
        )
    }
}
