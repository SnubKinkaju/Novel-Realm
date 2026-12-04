package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel

private const val HIGHLIGHT_FADE_MILLIS = 600

/** Below this opacity a fading highlight is no longer drawn. */
private const val VISIBLE_HIGHLIGHT_ALPHA = 0.01f

/**
 * The paragraphs of the chapter, with the reactions and comments of their passages. They sit directly in the
 * scrolling column: the offset each one reports is then its scroll target, which "go to passage" relies on.
 */
@Composable
internal fun ColumnScope.ChapterTextPanel(
    screen: ReaderScreenState,
    display: PageDisplay,
    viewModel: PassageSocialViewModel = viewModel(
        key = passagesKey(screen.chapterId),
        factory = PassageSocialViewModel.factory(screen.chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val reactions = rememberParagraphReactionsState(display.showInTextReactions)
    val highlightedBlock = screen.focus.highlightedBlock
    val highlightAlpha by animateFloatAsState(
        targetValue = if (highlightedBlock >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = HIGHLIGHT_FADE_MILLIS),
        label = "highlightAlpha",
    )

    screen.blocks.forEachIndexed { index, text ->
        if (index > 0) Spacer(Modifier.height(display.style.paragraphSpacing))
        ParagraphItem(
            paragraph = ParagraphContent(
                index = index,
                text = text,
                highlightAlpha = highlightAlpha.takeIf { index == highlightedBlock && it > VISIBLE_HIGHLIGHT_ALPHA },
                activity = uiState.activity[index],
            ),
            display = display,
            reactions = reactions,
            onAction = { action ->
                when (action) {
                    ParagraphAction.Tap -> screen.chrome.toggleBars()
                    is ParagraphAction.Measure -> screen.focus.recordOffset(index, action.y)
                    ParagraphAction.OpenThread -> viewModel.onAction(PassageSocialAction.OpenThread(index))
                    is ParagraphAction.React ->
                        viewModel.onAction(PassageSocialAction.ReactToBlock(index, action.emoji))
                }
            },
        )
    }
}

/** The key of the passages of a chapter: its text, its end and its thread sheet share one ViewModel. */
internal fun passagesKey(chapterId: Long): String = "passages-$chapterId"
