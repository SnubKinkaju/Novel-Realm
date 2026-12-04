package com.novelrealm.mobile.ui.reader.chapter.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.ui.gif.GifPickerActions
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderBarsActions
import com.novelrealm.mobile.ui.reader.chapter.overlay.QuoteActions
import com.novelrealm.mobile.ui.reader.chapter.overlay.ReaderSettingsActions
import com.novelrealm.mobile.ui.reader.chapter.overlay.ReaderSheetsActions
import com.novelrealm.mobile.ui.reader.chapter.page.ChapterPageActions
import com.novelrealm.mobile.ui.reader.chapter.swipe.SwipeDirection
import com.novelrealm.mobile.ui.reader.comment.composer.CommentComposerActions
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsActions
import com.novelrealm.mobile.ui.reader.passage.composer.PassageComposerActions
import com.novelrealm.mobile.ui.reader.passage.thread.PassageThreadActions
import com.novelrealm.mobile.ui.reader.passage.thread.ThreadCommentActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class ReaderActions(
    val page: ChapterPageActions,
    val bars: ReaderBarsActions,
    val sheets: ReaderSheetsActions,
    val onOpenChapter: (SwipeDirection) -> Unit,
)

/** What the actions act on, rebuilt only when one of them changes. */
data class ReaderActionTargets(
    val viewModels: ReaderViewModels,
    val chapter: ChapterViewModels,
    val screen: ReaderScreenState,
)

/** What the actions read at the moment they run. */
data class ReaderActionInputs(
    val route: ReaderRoute,
    val navigation: ReaderNavigation,
    val layers: ReaderLayers,
    val blocks: List<String>,
)

@Composable
fun rememberReaderActions(targets: ReaderActionTargets, inputs: ReaderActionInputs): ReaderActions {
    val currentInputs by rememberUpdatedState(inputs)
    val scope = rememberCoroutineScope()

    return remember(targets, scope) { ReaderActionsBuilder(targets, scope) { currentInputs }.build() }
}

private class ReaderActionsBuilder(
    targets: ReaderActionTargets,
    private val scope: CoroutineScope,
    private val inputs: () -> ReaderActionInputs,
) {
    private val reader = targets.viewModels.reader
    private val preferences = targets.viewModels.preferences
    private val gifPicker = targets.viewModels.gifPicker
    private val comments = targets.chapter.comments
    private val quote = targets.chapter.quote
    private val passages = targets.chapter.passages
    private val screen = targets.screen

    fun build(): ReaderActions = ReaderActions(
        page = pageActions(),
        bars = barsActions(),
        sheets = sheetsActions(),
        onOpenChapter = { direction ->
            when (direction) {
                SwipeDirection.PREVIOUS -> reader.openPrevious()
                SwipeDirection.NEXT -> reader.openNext()
            }
        },
    )

    private fun pageActions(): ChapterPageActions = ChapterPageActions(
        onOpenPrevious = reader::openPrevious,
        onOpenNext = reader::openNext,
        onSurfaceTap = ::closeTopmostLayer,
        onBlockOffset = ::recordBlockOffset,
        onOpenThread = passages::openThread,
        onReactToBlock = passages::reactToBlock,
        onReactionErrorShown = passages::reactionErrorShown,
        comments = ChapterCommentsActions(
            onWrite = comments.composer::startNewThread,
            onReply = comments.composer::startReply,
            onEdit = comments.composer::startEdit,
            onDelete = comments::delete,
            onReact = comments::react,
            onVote = comments::vote,
            onLoadMore = comments::loadMore,
            onRetry = comments::load,
            onOpenUser = { userId -> inputs().navigation.onOpenUser(userId) },
        ),
    )

    private fun barsActions(): ReaderBarsActions = ReaderBarsActions(
        onBack = { inputs().navigation.onBack() },
        onToggleSettings = screen.chrome::toggleSettings,
        onToggleFavorite = reader::toggleFavorite,
        onOpenPrevious = reader::openPrevious,
        onOpenNext = reader::openNext,
        onSeek = ::seek,
    )

    private fun sheetsActions(): ReaderSheetsActions = ReaderSheetsActions(
        settings = ReaderSettingsActions(
            onUpdate = preferences::update,
            onReset = preferences::reset,
            onClose = screen.chrome::closeSettings,
        ),
        commentComposer = CommentComposerActions(
            onDraftChange = comments.composer::setDraft,
            onSend = comments::send,
            onClose = comments.composer::closeComposer,
            onPickMention = comments.composer::pickMention,
            onOpenGifPicker = {
                comments.composer.openGifPicker()
                gifPicker.open()
            },
            onRemoveGif = comments.composer::removeGif,
        ),
        passageThread = passageThreadActions(),
        gifPicker = GifPickerActions(
            onPick = ::attachGif,
            onClose = {
                comments.composer.closeGifPicker()
                passages.gifAttachment.closePicker()
            },
            onQueryChange = gifPicker::setQuery,
            onFavoritesViewChange = gifPicker::setFavoritesView,
            onLoadMore = gifPicker::loadMore,
            onToggleFavorite = gifPicker::toggleFavorite,
        ),
        quote = QuoteActions(
            onConfirm = quote::save,
            onDismiss = quote::cancel,
            onConfirmationExpire = quote::confirmationShown,
        ),
        onCelebrationShown = passages::celebrationShown,
    )

    private fun passageThreadActions(): PassageThreadActions = PassageThreadActions(
        onQuote = ::quoteThreadBlock,
        onClose = passages::closeThread,
        comments = ThreadCommentActions(
            onReply = passages.draftEditor::startReply,
            onDelete = passages::delete,
            onReact = passages::reactToComment,
            onVote = passages::voteComment,
            onOpenUser = { userId -> inputs().navigation.onOpenUser(userId) },
        ),
        composer = PassageComposerActions(
            onDraftChange = passages.draftEditor::setDraft,
            onToggleSpoiler = passages.draftEditor::toggleSpoiler,
            onSend = passages::send,
            onCancelReply = passages.draftEditor::cancelReply,
            onPickMention = passages.draftEditor::pickMention,
            onInsertMention = passages.draftEditor::insertMentionTrigger,
            onOpenGifPicker = {
                passages.gifAttachment.openPicker()
                gifPicker.open()
            },
            onRemoveGif = passages.gifAttachment::remove,
        ),
    )

    /** The picker lies over the composer that opened it, and hands it the GIF. */
    private fun attachGif(gif: GifDto) {
        if (inputs().layers.commentGifPicker) comments.composer.attachGif(gif) else passages.gifAttachment.attach(gif)
    }

    /** A tap on the page first closes what is open, so that the reader never has to aim at the scrim. */
    private fun closeTopmostLayer() {
        when (inputs().layers.topmost) {
            ReaderLayer.COMMENT_GIF_PICKER -> comments.composer.closeGifPicker()
            ReaderLayer.PASSAGE_GIF_PICKER -> passages.gifAttachment.closePicker()
            ReaderLayer.SETTINGS -> screen.chrome.closeSettings()
            ReaderLayer.COMMENT_COMPOSER -> comments.composer.closeComposer()
            ReaderLayer.QUOTE_COMPOSER -> quote.cancel()
            ReaderLayer.PASSAGE_THREAD -> passages.closeThread()
            null -> screen.chrome.toggleBars()
        }
    }

    private fun recordBlockOffset(index: Int, y: Int) {
        if (inputs().route.highlightBlock >= 0) screen.focus.recordOffset(index, y)
    }

    private fun quoteThreadBlock() {
        val block = screen.focus.lastThreadBlock
        val text = inputs().blocks.getOrNull(block)

        passages.closeThread()
        if (text != null) quote.start(block, text)
    }

    private fun seek(fraction: Float) {
        scope.launch { screen.scroll.scrollToFraction(fraction) }
    }
}
