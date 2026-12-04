package com.novelrealm.mobile.feature.inbox.mycomments

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.inbox.feed.ChapterDestination
import com.novelrealm.mobile.feature.inbox.feed.EmptyFeedText
import com.novelrealm.mobile.feature.inbox.feed.FeedHeader
import com.novelrealm.mobile.feature.inbox.feed.FeedList
import com.novelrealm.mobile.feature.inbox.feed.FeedPage
import com.novelrealm.mobile.feature.inbox.feed.FeedSpec
import com.novelrealm.mobile.feature.inbox.feed.ScreenPadding
import com.novelrealm.mobile.feature.inbox.feed.commentDestination
import kotlinx.coroutines.delay

private const val ACTION_ERROR_MILLIS = 3_500L

private val NothingWrittenText = EmptyFeedText(
    icon = Icons.AutoMirrored.Outlined.Chat,
    title = "Tu n'as encore rien écrit",
    subtitle = "Tes commentaires de chapitre et de passage se retrouveront tous ici.",
)

internal fun messageCount(total: Long): String = when (total) {
    0L -> ""
    1L -> "1 message"
    else -> "$total messages"
}

/**
 * The "Mes commentaires" tab: everything the user wrote, chapter and passage alike, the most recent first. A card
 * reads the other way round from an alert: the author is known, what is sought is where it was said. Hence the novel
 * first, then the passage quoted, without which an inline comment means nothing, then the message.
 */
@Composable
internal fun MyCommentsPanel(
    listState: LazyListState,
    onOpenChapter: (ChapterDestination) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyCommentsViewModel = viewModel(factory = MyCommentsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MyCommentsContent(
        uiState = uiState,
        onAction = { action ->
            if (action is MyCommentsAction.Open) {
                commentDestination(action.comment)?.let(onOpenChapter)
            } else {
                viewModel.onAction(action)
            }
        },
        listState = listState,
        modifier = modifier,
    )
}

@Composable
internal fun MyCommentsContent(
    uiState: MyCommentsUiState,
    onAction: (MyCommentsAction) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    // The failure of a deletion clears itself: a banner that stays turns into scenery, and this one has no action.
    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(uiState.actionError) {
        if (uiState.actionError != null) {
            delay(ACTION_ERROR_MILLIS)
            currentOnAction(MyCommentsAction.ActionErrorShown)
        }
    }

    Column(modifier = modifier) {
        FeedHeader(
            start = {
                Text(
                    text = messageCount(uiState.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        uiState.actionError?.let { message -> ActionErrorBanner(message = message) }
        FeedList(
            page = FeedPage(
                items = uiState.comments,
                isLoading = uiState.isLoading,
                error = uiState.error,
                isLoadingMore = uiState.isLoadingMore,
                endReached = uiState.endReached,
            ),
            spec = FeedSpec(
                key = { it.feedKey },
                dateOf = { it.createdAt },
                empty = NothingWrittenText,
                onRetry = { onAction(MyCommentsAction.Retry) },
                onLoadMore = { onAction(MyCommentsAction.LoadMore) },
            ),
            listState = listState,
        ) { comment ->
            MyCommentCard(
                comment = comment,
                onOpen = { onAction(MyCommentsAction.Open(comment)) },
                onDelete = { onAction(MyCommentsAction.Delete(comment)) },
            )
        }
    }
}

@Composable
private fun ActionErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
