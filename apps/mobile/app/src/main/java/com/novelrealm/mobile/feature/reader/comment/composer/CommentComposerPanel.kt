package com.novelrealm.mobile.feature.reader.comment.composer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsViewModel
import com.novelrealm.mobile.feature.reader.comment.discussion.commentsKey
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerPanel
import com.novelrealm.mobile.feature.reader.overlay.ScrimmedSheet
import com.novelrealm.mobile.feature.reader.page.CoverPageEffect
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState

/**
 * The composer of the chapter discussion, laid over the page, and the GIF picker it opens above itself. It shares the
 * ViewModel of the discussion shown at the end of the chapter, whose buttons open it.
 */
@Composable
internal fun BoxScope.CommentComposerPanel(
    screen: ReaderScreenState,
    viewModel: ChapterCommentsViewModel = viewModel(
        key = commentsKey(screen.chapterId),
        factory = ChapterCommentsViewModel.factory(screen.chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CoverPageEffect(covering = uiState.composerOpen, chrome = screen.chrome)
    ScrimmedSheet(
        visible = uiState.composerOpen,
        onDismiss = { viewModel.onAction(ChapterCommentsAction.CloseComposer) },
    ) {
        CommentComposerSheet(uiState = uiState, onAction = viewModel::onAction)
    }

    GifPickerPanel(
        visible = uiState.gifPickerOpen,
        onPick = { gif -> viewModel.onAction(ChapterCommentsAction.AttachGif(gif)) },
        onClose = { viewModel.onAction(ChapterCommentsAction.CloseGifPicker) },
    )
}
