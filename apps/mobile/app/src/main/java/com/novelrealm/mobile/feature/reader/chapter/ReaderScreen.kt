package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.feature.reader.comment.composer.CommentComposerPanel
import com.novelrealm.mobile.feature.reader.overlay.ScrimmedSheet
import com.novelrealm.mobile.feature.reader.page.ChapterPage
import com.novelrealm.mobile.feature.reader.page.ChapterPageContent
import com.novelrealm.mobile.feature.reader.page.NO_CHAPTER_ID
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.page.ReaderBarsContent
import com.novelrealm.mobile.feature.reader.page.ReaderBottomBar
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.page.ReaderTopBar
import com.novelrealm.mobile.feature.reader.page.rememberReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.text.readerBlocks
import com.novelrealm.mobile.feature.reader.passage.thread.PassageOverlayPanel
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteAction
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteViewModel
import com.novelrealm.mobile.feature.reader.quote.creation.QuotePanel
import com.novelrealm.mobile.feature.reader.quote.creation.quotesKey
import com.novelrealm.mobile.feature.reader.style.ReaderSettingsSheet
import com.novelrealm.mobile.feature.reader.style.ReaderStyle
import com.novelrealm.mobile.feature.reader.style.rememberReaderStyle
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipe
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeLayout
import com.novelrealm.mobile.feature.reader.swipe.SwipeDirection
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    navigation: ReaderNavigation,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ReaderContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                ReaderAction.Back -> navigation.onBack()
                is ReaderAction.OpenUser -> navigation.onOpenUser(action.userId)
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

/**
 * The page of the chapter under its bars, then what covers it: the settings sheet and the panels of the discussion,
 * the passages and the quotes, each over its own ViewModel keyed by the chapter, so that changing chapter brings a
 * fresh discussion with nothing to empty by hand.
 */
@Composable
internal fun ReaderContent(
    uiState: ReaderUiState,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chapterText = uiState.chapter?.content
    val blocks = remember(chapterText) { chapterText?.let(::readerBlocks).orEmpty() }
    val screen = rememberReaderScreenState(uiState.chapter?.id ?: NO_CHAPTER_ID, blocks, uiState.route.block)
    val style = rememberReaderStyle(uiState.preferences)
    val scope = rememberCoroutineScope()
    val onScreenAction: (ReaderAction) -> Unit = { action ->
        when (action) {
            ReaderAction.ToggleSettings -> screen.chrome.toggleSettings()
            ReaderAction.CloseSettings -> screen.chrome.closeSettings()
            is ReaderAction.Seek -> scope.launch { screen.scroll.scrollToFraction(action.fraction) }
            else -> onAction(action)
        }
    }

    ReaderEffect(
        uiState = uiState,
        screen = screen,
        onScrollPercent = { percent -> onAction(ReaderAction.ScrollPercent(percent)) },
    )

    // Every sheet lies over a scrim that catches the taps, so a tap that reaches the page only toggles the bars.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(style.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = screen.chrome::toggleBars,
            ),
    ) {
        ReaderPageArea(uiState = uiState, screen = screen, style = style, onAction = onScreenAction)
        ReaderBars(uiState = uiState, screen = screen, onAction = onScreenAction)
        ReaderOverlayPanel(uiState = uiState, screen = screen, onAction = onScreenAction)
    }
}

@Composable
private fun ReaderPageArea(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    style: ReaderStyle,
    onAction: (ReaderAction) -> Unit,
) {
    val chapter = uiState.chapter
    val error = uiState.error

    when {
        uiState.isLoading -> LoadingScreen()
        error != null -> EmptyScreen(
            message = error,
            actionLabel = "Retour",
            onAction = { onAction(ReaderAction.Back) },
        )

        chapter != null -> ChapterSwipeLayout(
            swipe = ChapterSwipe(
                enabled = !screen.chrome.pageCovered,
                previous = uiState.previousChapter,
                next = uiState.nextChapter,
                foreground = style.foreground,
                onOpen = { direction ->
                    when (direction) {
                        SwipeDirection.PREVIOUS -> onAction(ReaderAction.OpenPrevious)
                        SwipeDirection.NEXT -> onAction(ReaderAction.OpenNext)
                    }
                },
            ),
            state = screen.swipe,
        ) { offset ->
            ChapterPage(
                content = ChapterPageContent(
                    chapter = chapter,
                    previous = uiState.previousChapter,
                    next = uiState.nextChapter,
                    display = PageDisplay(
                        style = style,
                        showInTextComments = uiState.preferences.inTextComments,
                        showInTextReactions = uiState.preferences.inTextReactions,
                    ),
                ),
                screen = screen,
                onAction = onAction,
                modifier = Modifier
                    .fillMaxSize()
                    .then(offset)
                    .verticalScroll(screen.scroll),
            )
        }
    }
}

/** The bars read the reading percentage here, so that scrolling recomposes them and not the page. */
@Composable
private fun BoxScope.ReaderBars(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
) {
    val chrome = screen.chrome
    val bars = ReaderBarsContent(
        title = uiState.chapter?.displayTitle.orEmpty(),
        subtitle = chapterSubtitle(uiState),
        percent = screen.percent,
        isFavorite = uiState.isFavorite,
        settingsOpen = chrome.settingsOpen,
        hasPrevious = uiState.hasPrevious,
        hasNext = uiState.hasNext,
    )

    ReaderTopBar(
        visible = chrome.barsVisible,
        content = bars,
        onAction = onAction,
        modifier = Modifier.align(Alignment.TopCenter),
    )

    ReaderBottomBar(
        visible = chrome.barsVisible && !chrome.settingsOpen,
        content = bars,
        onAction = onAction,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
}

/**
 * The sheets in their stacking order; each panel lays the confirmations of its own actions over its sheets. The quote's
 * ViewModel is held here, beside the thread of a passage that opens the quote sheet.
 */
@Composable
private fun BoxScope.ReaderOverlayPanel(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
    quoteViewModel: ChapterQuoteViewModel = viewModel(
        key = quotesKey(screen.chapterId),
        factory = ChapterQuoteViewModel.factory(screen.chapterId),
    ),
) {
    val quote by quoteViewModel.uiState.collectAsStateWithLifecycle()
    val onOverlayAction: (ReaderAction) -> Unit = { action ->
        when (action) {
            is ReaderAction.Quote -> quoteViewModel.onAction(
                ChapterQuoteAction.Start(blockIndex = action.block.index, blockText = action.block.text),
            )
            else -> onAction(action)
        }
    }

    ScrimmedSheet(visible = screen.chrome.settingsOpen, onDismiss = { onAction(ReaderAction.CloseSettings) }) {
        ReaderSettingsSheet(
            prefs = uiState.preferences,
            onUpdate = { transform -> onAction(ReaderAction.UpdatePreferences(transform)) },
            onReset = { onAction(ReaderAction.ResetPreferences) },
        )
    }

    CommentComposerPanel(screen = screen)
    PassageOverlayPanel(
        screen = screen,
        showComments = uiState.preferences.inTextComments,
        onAction = onOverlayAction,
    )

    QuotePanel(uiState = quote, chrome = screen.chrome, onAction = quoteViewModel::onAction)
}

private fun chapterSubtitle(uiState: ReaderUiState): String = buildString {
    append("Chapitre ${uiState.chapter?.chapterNumber ?: ""}")

    if (uiState.position > 0) {
        append(" · ${uiState.position}/${uiState.chapters.size}")
    }
}
