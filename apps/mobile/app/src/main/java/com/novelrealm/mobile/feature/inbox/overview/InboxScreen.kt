package com.novelrealm.mobile.feature.inbox.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.chip.NrFilterPills
import com.novelrealm.mobile.core.designsystem.choice.NrChoice
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceGroup
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.refresh.PullRefresh
import com.novelrealm.mobile.core.designsystem.refresh.PullRefreshSpec
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.feature.inbox.alerts.KIND_ACCEPTED
import com.novelrealm.mobile.feature.inbox.alerts.KIND_CHAPTER
import com.novelrealm.mobile.feature.inbox.alerts.KIND_FOLLOWER
import com.novelrealm.mobile.feature.inbox.alerts.KIND_REQUEST
import com.novelrealm.mobile.feature.inbox.alerts.NoticeEvents
import com.novelrealm.mobile.feature.inbox.alerts.NoticeGroup
import com.novelrealm.mobile.feature.inbox.alerts.NoticeRow
import com.novelrealm.mobile.feature.inbox.alerts.NoticeRowSpec
import com.novelrealm.mobile.feature.inbox.alerts.groupNotices
import com.novelrealm.mobile.feature.inbox.feed.FeedList
import com.novelrealm.mobile.feature.inbox.feed.FeedPage
import com.novelrealm.mobile.feature.inbox.feed.FeedSpec
import com.novelrealm.mobile.feature.inbox.feed.notificationDestination

private val Filters = listOf(NrChoice(false, "Toutes"), NrChoice(true, "Non lues"))
private const val EMPTY_ALL = "Aucune notification\nLes réponses, mentions et réactions à vos commentaires, " +
    "et vos nouveaux abonnés, apparaîtront ici."
private const val EMPTY_UNREAD = "Aucune notification non lue\nVous êtes à jour."

@Composable
fun InboxScreen(navigation: InboxNavigation, modifier: Modifier = Modifier,
    viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    InboxContent(state, { action ->
        when (action) {
            InboxAction.Back -> navigation.onBack()
            is InboxAction.OpenNovel -> navigation.onOpenNovel(action.id)
            is InboxAction.OpenMember -> navigation.onOpenMember(action.id)
            is InboxAction.Open -> viewModel.onAction(if (navigation.open(action, state.viewerId)) action
                else InboxAction.Unavailable)
            else -> viewModel.onAction(action)
        }
    }, modifier)
}

/**
 * A comment opens the reader at its place; a follow opens the member, and several new followers the list of the
 * [viewer]'s followers; a chapter the reader, or its novel.
 */
private fun InboxNavigation.open(row: InboxAction.Open, viewer: Long?): Boolean {
    val notice = row.notice
    val destination = when (notice.kind) {
        KIND_FOLLOWER -> viewer?.takeIf { row.ids.size > 1 }?.let { onOpenFollowers(it, row.ids.size) }
            ?: notice.actorId?.let(onOpenMember)
        KIND_ACCEPTED, KIND_REQUEST -> notice.actorId?.let(onOpenMember)
        KIND_CHAPTER -> notificationDestination(notice)?.let(onOpenChapter) ?: notice.novelId?.let(onOpenNovel)
        else -> notificationDestination(notice)?.let(onOpenChapter)
    }

    return destination != null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InboxContent(uiState: InboxUiState, onAction: (InboxAction) -> Unit, modifier: Modifier = Modifier) {
    val queue = NrNoticeQueue(uiState.notices) { id, _ -> onAction(InboxAction.MessageShown(id)) }
    val day = rememberLocalDay()
    val rows = uiState.visibleNotifications
    val groups = remember(rows, day) { groupNotices(rows, day.zone) }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll -> InboxBar(uiState.visibleCount > 0, onAction, scroll) },
        snackbarHost = { NrSnackbarHost(queue) }), options = ScaffoldOptions(containerColor =
        MaterialTheme.colorScheme.surface)) { insets ->
        Column(Modifier.padding(insets)) {
            NrFilterPills(NrChoiceGroup(Filters, uiState.unreadOnly), { onAction(InboxAction.ShowUnreadOnly(it)) },
                Modifier.padding(horizontal = NrSpace.lg))
            val pull = PullRefreshSpec(uiState.isLoading && rows.isNotEmpty(), true, { onAction(InboxAction.Retry) })

            PullRefresh(pull) {
                InboxRows(uiState, InboxRowsData(groups, day), onAction)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxBar(unread: Boolean, onAction: (InboxAction) -> Unit, scroll: TopAppBarScrollBehavior) {
    AppBar("Notifications", options = AppBarOptions(navigateUp = { onAction(InboxAction.Back) },
        scrollBehavior = scroll, actions = {
            IconButton({ onAction(InboxAction.MarkAllRead) }, enabled = unread) {
                Icon(Icons.Outlined.DoneAll, "Tout marquer comme lu")
            }
        }))
}

private data class InboxRowsData(val groups: List<NoticeGroup>, val day: LocalDay)

@Composable
private fun InboxRows(state: InboxUiState, data: InboxRowsData, onAction: (InboxAction) -> Unit) {
    val page = FeedPage(data.groups, state.isLoading, state.error, state.offline && !networkAvailable(),
        state.isLoadingMore, state.nextCursor != null && !state.readingAll, state.pageError)
    val spec = FeedSpec<NoticeGroup>({ it.lead.id }, { it.lead.createdAt },
        if (state.unreadOnly) EMPTY_UNREAD else EMPTY_ALL, { onAction(InboxAction.Retry) },
        { onAction(InboxAction.LoadMore) }, emptyIcon = Icons.Outlined.NotificationsNone)

    FeedList(page, spec, data.day) { group ->
        val lead = group.lead
        NoticeRow(NoticeRowSpec(group, state.covers[lead.novelId], lead.id in state.answering), NoticeEvents(
            open = { onAction(InboxAction.Open(lead, group.ids)) },
            changeRead = { onAction(InboxAction.ChangeRead(group.ids, !group.read)) },
            openNovel = { onAction(InboxAction.OpenNovel(it)) },
            openMember = { onAction(InboxAction.OpenMember(it)) },
            answer = { onAction(InboxAction.AnswerRequest(lead, it)) },
        ))
    }
}
