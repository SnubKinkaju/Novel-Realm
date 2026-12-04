package com.novelrealm.mobile.ui.inbox

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.notifications.NotificationsViewModel

private const val PASSAGE_COMMENT_KIND = "PASSAGE_COMMENT"
private const val NO_BLOCK = -1
private const val BADGE_LIMIT = 9
private const val SWITCH_ALPHA = 0.45f

private val BadgeMinSize = 18.dp
private val BadgeFontSize = 10.sp

/**
 * [onOpenChapter] opens the reader at the passage `blockIndex` when it is not negative, and on the chapter discussion
 * when `openComments` is true.
 */
data class InboxNavigation(
    val onBack: () -> Unit,
    val onOpenChapter: (novelId: Long, chapterId: Long, blockIndex: Int, openComments: Boolean) -> Unit,
)

internal enum class InboxTab { Alerts, Mine }

/** Where a notification or a comment of the user leads in the reader; a deleted novel or chapter leads nowhere. */
internal data class ChapterTarget(
    val novelId: Long,
    val chapterId: Long,
    val blockIndex: Int,
    val openComments: Boolean,
)

internal fun notificationTarget(notification: NotificationDto): ChapterTarget? = chapterTarget(
    novelId = notification.novelId,
    chapterId = notification.chapterId,
    passageBlock = notification.blockIndex,
    isPassage = notification.commentKind == PASSAGE_COMMENT_KIND,
)

internal fun commentTarget(comment: MyCommentDto): ChapterTarget? = chapterTarget(
    novelId = comment.novelId,
    chapterId = comment.chapterId,
    passageBlock = comment.blockIndex,
    isPassage = comment.isPassage,
)

private fun chapterTarget(novelId: Long?, chapterId: Long?, passageBlock: Int?, isPassage: Boolean): ChapterTarget? {
    if (novelId == null || chapterId == null) return null
    val blockIndex = if (isPassage) passageBlock ?: NO_BLOCK else NO_BLOCK
    return ChapterTarget(novelId, chapterId, blockIndex, openComments = !isPassage)
}

/**
 * The activity of the user in one page with two tabs: what others address to them, and what they wrote. Both answer
 * the same question, what happened around my comments, so passing from one to the other costs no navigation. The
 * comments of the user are asked for only when their tab first opens.
 */
@Composable
fun InboxScreen(
    navigation: InboxNavigation,
    modifier: Modifier = Modifier,
    notificationsViewModel: NotificationsViewModel = viewModel {
        NotificationsViewModel(ServiceLocator.notificationRepository)
    },
    myCommentsViewModel: MyCommentsViewModel = viewModel {
        MyCommentsViewModel(
            userRepository = ServiceLocator.userRepository,
            commentRepository = ServiceLocator.commentRepository,
            passageRepository = ServiceLocator.passageRepository,
        )
    },
) {
    val notificationsState by notificationsViewModel.state.collectAsState()
    val myCommentsState by myCommentsViewModel.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(InboxTab.Alerts) }
    val alertsListState = rememberLazyListState()
    val commentsListState = rememberLazyListState()

    LaunchedEffect(tab) {
        if (tab == InboxTab.Mine) myCommentsViewModel.open()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        InboxHeader(onBack = navigation.onBack)
        InboxTabs(selected = tab, unreadCount = notificationsState.unreadCount, onSelect = { tab = it })
        when (tab) {
            InboxTab.Alerts -> InboxAlerts(
                state = notificationsState,
                actions = alertsActions(notificationsViewModel, navigation),
                listState = alertsListState,
            )
            InboxTab.Mine -> InboxMyComments(
                state = myCommentsState,
                actions = myCommentsActions(myCommentsViewModel, navigation),
                listState = commentsListState,
            )
        }
    }
}

private fun alertsActions(viewModel: NotificationsViewModel, navigation: InboxNavigation) = AlertsActions(
    onShowUnreadOnly = viewModel::setUnreadOnly,
    onMarkAllRead = viewModel::markAllRead,
    onRetry = viewModel::load,
    onLoadMore = viewModel::loadMore,
    onOpen = { notification ->
        viewModel.markRead(notification)
        notificationTarget(notification)?.let { navigation.open(it) }
    },
)

private fun myCommentsActions(viewModel: MyCommentsViewModel, navigation: InboxNavigation) = MyCommentsActions(
    onRetry = viewModel::load,
    onLoadMore = viewModel::loadMore,
    onOpen = { comment -> commentTarget(comment)?.let { navigation.open(it) } },
    onDelete = viewModel::delete,
    onActionErrorShown = viewModel::actionErrorShown,
)

private fun InboxNavigation.open(target: ChapterTarget) {
    onOpenChapter(target.novelId, target.chapterId, target.blockIndex, target.openComments)
}

@Composable
private fun InboxHeader(onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
        }
        Text(text = "Activité", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

/**
 * A two position switch rather than underlined tabs: on a page that will only ever have two, a filled segment says
 * "you are here" better than a 2 dp line, and the finger aims at a surface rather than a line.
 */
@Composable
private fun InboxTabs(selected: InboxTab, unreadCount: Long, onSelect: (InboxTab) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = SWITCH_ALPHA),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 12.dp),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            TabSegment(label = "Reçues", badge = unreadCount, selected = selected == InboxTab.Alerts) {
                onSelect(InboxTab.Alerts)
            }
            TabSegment(label = "Mes commentaires", badge = 0, selected = selected == InboxTab.Mine) {
                onSelect(InboxTab.Mine)
            }
        }
    }
}

@Composable
private fun RowScope.TabSegment(
    label: String,
    badge: Long,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.surface else Color.Transparent,
        label = "segment-bg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
        label = "segment-fg",
    )

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = content,
            maxLines = 1,
        )
        if (badge > 0) {
            Spacer(Modifier.width(6.dp))
            CountBadge(count = badge)
        }
    }
}

@Composable
private fun CountBadge(count: Long) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = BadgeMinSize, minHeight = BadgeMinSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 5.dp),
    ) {
        Text(
            text = if (count > BADGE_LIMIT) "$BADGE_LIMIT+" else count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontSize = BadgeFontSize,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
