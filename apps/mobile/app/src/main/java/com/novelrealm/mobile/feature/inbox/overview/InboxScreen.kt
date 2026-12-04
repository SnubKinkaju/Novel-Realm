package com.novelrealm.mobile.feature.inbox.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.inbox.alerts.AlertList
import com.novelrealm.mobile.feature.inbox.feed.ChapterDestination
import com.novelrealm.mobile.feature.inbox.feed.notificationDestination
import com.novelrealm.mobile.feature.inbox.mycomments.MyCommentsPanel

/**
 * The activity of the user in one page with two tabs: what others address to them, and what they wrote. Both answer
 * the same question, what happened around my comments, so passing from one to the other costs no navigation. The
 * comments of the user are asked for only when their tab first opens, since their panel creates its ViewModel then.
 */
@Composable
fun InboxScreen(
    navigation: InboxNavigation,
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    InboxContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                InboxAction.Back -> navigation.onBack()
                is InboxAction.OpenChapter -> navigation.open(action.destination)
                is InboxAction.OpenNotification -> {
                    viewModel.onAction(action)
                    notificationDestination(action.notification)?.let { navigation.open(it) }
                }
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

private fun InboxNavigation.open(destination: ChapterDestination) {
    onOpenChapter(destination.novelId, destination.chapterId, destination.blockIndex, destination.openComments)
}

@Composable
internal fun InboxContent(
    uiState: InboxUiState,
    onAction: (InboxAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableStateOf(InboxTab.Alerts) }
    val alertsListState = rememberLazyListState()
    val commentsListState = rememberLazyListState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        InboxHeader(onBack = { onAction(InboxAction.Back) })
        InboxTabs(selected = tab, unreadCount = uiState.unreadCount, onSelect = { tab = it })

        when (tab) {
            InboxTab.Alerts -> AlertList(uiState = uiState, onAction = onAction, listState = alertsListState)
            InboxTab.Mine -> MyCommentsPanel(
                listState = commentsListState,
                onOpenChapter = { onAction(InboxAction.OpenChapter(it)) },
            )
        }
    }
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
