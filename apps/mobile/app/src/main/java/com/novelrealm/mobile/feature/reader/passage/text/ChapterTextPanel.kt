package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionCount
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.feature.reader.quote.selection.rememberParagraphSelection
import com.novelrealm.mobile.feature.reader.reaction.ReactionPalettePanel

private const val HIGHLIGHT_FADE_MILLIS = 600

/**
 * The first [paragraphs] paragraphs of the chapter, with the reactions and comments of their passages. They sit
 * directly in the scrolling column: the offset each one reports is then its scroll target, which "go to passage"
 * relies on.
 */
@Composable
internal fun ColumnScope.ChapterTextPanel(
    screen: ReaderScreenState,
    display: PageDisplay,
    paragraphs: Int,
    viewModel: PassageSocialViewModel = viewModel(
        key = passagesKey(screen.chapterId),
        factory = PassageSocialViewModel.factory(screen.chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val reactions = rememberParagraphReactionsState(display.showInTextReactions)
    val highlightedBlock = screen.focus.highlightedBlock
    val highlightAlpha = animateFloatAsState(
        targetValue = if (highlightedBlock >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = HIGHLIGHT_FADE_MILLIS),
        label = "highlightAlpha",
    )

    // The fade is read where the highlight is drawn, so that it redraws one paragraph instead of recomposing them all.
    val highlight = remember(highlightAlpha) { { highlightAlpha.value } }
    val measured = screen.focus.requestedBlock >= 0

    ReactionPalettePanel(content = { palette ->
        screen.blocks.take(paragraphs).forEachIndexed { index, text ->
            if (index > 0) Spacer(Modifier.height(display.style.paragraphSpacing))
            ParagraphItem(
                paragraph = ParagraphContent(
                    index = index,
                    text = text,
                    selection = rememberParagraphSelection(screen.quote, screen.scroll, index),
                    highlight = highlight.takeIf { index == highlightedBlock },
                    activity = uiState.activity[index],
                    measured = measured,
                ),
                display = display,
                reactions = reactions,
                onAction = { action ->
                    when (action) {
                        ParagraphAction.Tap -> screen.chrome.toggleBars()
                        is ParagraphAction.Measure -> screen.focus.recordOffset(index, action.y)
                        ParagraphAction.OpenThread -> viewModel.onAction(PassageSocialAction.OpenThread(index))
                    }
                },
            )
        }

        display.style.appearance.ParagraphReactionOverlays(palette, reactions) { index ->
            val activity = uiState.activity[index]

            ReactionTarget(
                reactions = activity?.reactions.orEmpty().map { tally ->
                    ReactionCount(tally.emoji, tally.count, tally.emoji in activity?.myReactions.orEmpty())
                },
                onPick = { emoji -> viewModel.onAction(PassageSocialAction.ReactToBlock(index, emoji)) },
            )
        }
    })
}

/** The key of the passages of a chapter: its text, its end and its thread sheet share one ViewModel. */
internal fun passagesKey(chapterId: Long): String = "passages-$chapterId"
