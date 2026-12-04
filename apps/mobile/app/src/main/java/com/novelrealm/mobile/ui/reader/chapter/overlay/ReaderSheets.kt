package com.novelrealm.mobile.ui.reader.chapter.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.data.local.ReaderPreferences
import com.novelrealm.mobile.ui.gif.GifPickerActions
import com.novelrealm.mobile.ui.gif.GifPickerSheet
import com.novelrealm.mobile.ui.gif.GifPickerState
import com.novelrealm.mobile.ui.reader.appearance.ReaderPreferencesUpdate
import com.novelrealm.mobile.ui.reader.appearance.ReaderSettingsSheet
import com.novelrealm.mobile.ui.reader.comment.composer.CommentComposerActions
import com.novelrealm.mobile.ui.reader.comment.composer.CommentComposerSheet
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.ui.reader.passage.reaction.EmojiRain
import com.novelrealm.mobile.ui.reader.passage.social.PassageSocialUiState
import com.novelrealm.mobile.ui.reader.passage.thread.PassageThreadActions
import com.novelrealm.mobile.ui.reader.passage.thread.PassageThreadSheet
import com.novelrealm.mobile.ui.reader.quote.ChapterQuoteUiState
import com.novelrealm.mobile.ui.reader.quote.QuoteComposerSheet
import com.novelrealm.mobile.ui.sheet.SheetScrim

/**
 * The social side of a chapter: its discussion, the quote being written, and the reactions and threads of its
 * passages. Kept apart because quoting is a private gesture and commenting a public one.
 */
data class ChapterSocialState(
    val comments: ChapterCommentsUiState = ChapterCommentsUiState(),
    val quote: ChapterQuoteUiState = ChapterQuoteUiState(),
    val passages: PassageSocialUiState = PassageSocialUiState(),
)

data class ReaderSettingsActions(
    val onUpdate: ReaderPreferencesUpdate,
    val onReset: () -> Unit,
    val onClose: () -> Unit,
)

data class QuoteActions(
    val onConfirm: (startOffset: Int, endOffset: Int) -> Unit,
    val onDismiss: () -> Unit,
    val onConfirmationExpire: () -> Unit,
)

data class ReaderSheetsActions(
    val settings: ReaderSettingsActions,
    val commentComposer: CommentComposerActions,
    val passageThread: PassageThreadActions,
    /** The GIF picker serves whichever composer opened it, one at a time. */
    val gifPicker: GifPickerActions,
    val quote: QuoteActions,
    val onCelebrationShown: () -> Unit,
)

data class ReaderSheetsContent(
    val settingsOpen: Boolean,
    val preferences: ReaderPreferences,
    val social: ChapterSocialState,
    val gifPicker: GifPickerState,
)

/** The sheets in their stacking order, then the reaction celebration and the quote confirmation on top of all. */
@Composable
fun BoxScope.ReaderSheets(content: ReaderSheetsContent, actions: ReaderSheetsActions) {
    val social = content.social

    ScrimmedSheet(visible = content.settingsOpen, onDismiss = actions.settings.onClose) {
        ReaderSettingsSheet(
            prefs = content.preferences,
            onUpdate = actions.settings.onUpdate,
            onReset = actions.settings.onReset,
        )
    }
    CommentComposerLayer(comments = social.comments, actions = actions.commentComposer)
    PassageThreadLayer(content = content, actions = actions.passageThread)
    GifPickerLayer(content = content, actions = actions.gifPicker)
    QuoteComposerLayer(quote = social.quote, actions = actions.quote)

    // The celebration acknowledges a reaction whose panel just closed. It catches no gesture: taps go through it.
    social.passages.celebration?.let { emoji ->
        EmojiRain(emoji = emoji, onDone = actions.onCelebrationShown)
    }
    QuoteConfirmation(message = social.quote.confirmation, onExpire = actions.quote.onConfirmationExpire)
}

@Composable
private fun BoxScope.CommentComposerLayer(comments: ChapterCommentsUiState, actions: CommentComposerActions) {
    ScrimmedSheet(visible = comments.composerOpen, onDismiss = actions.onClose) {
        CommentComposerSheet(state = comments, actions = actions)
    }
}

@Composable
private fun BoxScope.PassageThreadLayer(content: ReaderSheetsContent, actions: PassageThreadActions) {
    val passages = content.social.passages

    ScrimmedSheet(visible = passages.threadBlock != null, onDismiss = actions.onClose) {
        PassageThreadSheet(
            state = passages,
            showComments = content.preferences.inTextComments,
            actions = actions,
        )
    }
}

/** Comes above the composer that opened it. */
@Composable
private fun BoxScope.GifPickerLayer(content: ReaderSheetsContent, actions: GifPickerActions) {
    val visible = content.social.comments.gifPickerOpen || content.social.passages.gifPickerOpen

    ScrimmedSheet(visible = visible, onDismiss = actions.onClose) {
        GifPickerSheet(state = content.gifPicker, actions = actions)
    }
}

@Composable
private fun BoxScope.QuoteComposerLayer(quote: ChapterQuoteUiState, actions: QuoteActions) {
    ScrimmedSheet(visible = quote.blockIndex != null, onDismiss = actions.onDismiss) {
        QuoteComposerSheet(state = quote, onConfirm = actions.onConfirm, onDismiss = actions.onDismiss)
    }
}

/** A sheet that rises from the bottom of the reader over a scrim, which closes it when touched. */
@Composable
private fun BoxScope.ScrimmedSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        SheetScrim(onDismiss = onDismiss, modifier = Modifier.fillMaxSize())
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        content()
    }
}
