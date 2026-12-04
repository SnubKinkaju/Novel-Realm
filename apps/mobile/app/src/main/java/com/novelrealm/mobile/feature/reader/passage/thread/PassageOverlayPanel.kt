package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerPanel
import com.novelrealm.mobile.feature.reader.overlay.EmojiRainAnimation
import com.novelrealm.mobile.feature.reader.overlay.ScrimmedSheet
import com.novelrealm.mobile.feature.reader.page.CoverPageEffect
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.feature.reader.passage.text.passagesKey
import kotlinx.coroutines.delay

private const val REACTION_ERROR_MILLIS = 4_000L

private val ReactionErrorBottomGap = 88.dp

/**
 * What the passages lay over the page: the error of a reaction made on the text, the thread sheet of a passage with
 * the GIF picker of its composer, and the rain that acknowledges a reaction. The panel shares the ViewModel of the
 * text of the chapter, whose paragraphs open the threads; the quote of a passage and a profile go to the screen.
 */
@Composable
internal fun BoxScope.PassageOverlayPanel(
    screen: ReaderScreenState,
    showComments: Boolean,
    onAction: (ReaderAction) -> Unit,
    viewModel: PassageSocialViewModel = viewModel(
        key = passagesKey(screen.chapterId),
        factory = PassageSocialViewModel.factory(screen.chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val threadOpen = uiState.threadBlock != null

    uiState.reactionError?.let { message ->
        ReactionErrorBanner(
            message = message,
            onDismiss = { viewModel.onAction(PassageSocialAction.ReactionErrorShown) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    CoverPageEffect(covering = threadOpen, chrome = screen.chrome)
    ScrimmedSheet(visible = threadOpen, onDismiss = { viewModel.onAction(PassageSocialAction.CloseThread) }) {
        PassageThreadSheet(
            uiState = uiState,
            showComments = showComments,
            onAction = { action ->
                when (action) {
                    PassageSocialAction.QuoteThreadBlock -> {
                        val block = uiState.threadBlock?.let(screen::quotedBlock)

                        if (block != null) onAction(ReaderAction.Quote(block))
                        viewModel.onAction(PassageSocialAction.CloseThread)
                    }
                    is PassageSocialAction.OpenUser -> onAction(ReaderAction.OpenUser(action.userId))
                    else -> viewModel.onAction(action)
                }
            },
        )
    }

    GifPickerPanel(
        visible = uiState.gifPickerOpen,
        onPick = { gif -> viewModel.onAction(PassageSocialAction.AttachGif(gif)) },
        onClose = { viewModel.onAction(PassageSocialAction.CloseGifPicker) },
    )

    // The celebration acknowledges a reaction whose panel just closed. It catches no gesture: taps go through it.
    uiState.celebration?.let { emoji ->
        EmojiRainAnimation(emoji = emoji, onDone = { viewModel.onAction(PassageSocialAction.CelebrationShown) })
    }
}

/** A reaction made on the page fails on the page, the thread sheet being closed; the banner clears itself. */
@Composable
private fun ReactionErrorBanner(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(message) {
        delay(REACTION_ERROR_MILLIS)
        currentOnDismiss()
    }

    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = ReactionErrorBottomGap),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
