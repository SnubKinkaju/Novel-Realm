package com.novelrealm.mobile.feature.reader.reactors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.ui.comment.reaction.ReactorsSheet
import com.novelrealm.mobile.core.ui.comment.reaction.ReactorsSheetActions

/**
 * Gives its [content] the opening of the list of who reacted to a message, and shows that list over it. [passage]
 * says whether the messages are comments of a passage; a reader opened from the list closes it.
 */
@Composable
internal fun ReactorsPanel(
    passage: Boolean,
    onOpenUser: (Long) -> Unit,
    viewModel: ReactorsViewModel = viewModel(key = reactorsKey(passage), factory = ReactorsViewModel.Factory),
    content: @Composable (onShowReactions: (commentId: Long) -> Unit) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val close = { viewModel.onAction(ReactorsAction.Close) }

    val show = remember(viewModel, passage) {
        { commentId: Long -> viewModel.onAction(ReactorsAction.Open(commentId, passage)) }
    }

    content(show)

    if (uiState.commentId != null) {
        ReactorsSheet(uiState.details, ReactorsSheetActions(
            onOpenUser = { userId ->
                close()
                onOpenUser(userId)
            },
            onRetry = { viewModel.onAction(ReactorsAction.Retry) },
            onDismiss = close,
        ))
    }
}

private fun reactorsKey(passage: Boolean): String = if (passage) "passage-reactors" else "chapter-reactors"
