package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.passage.CardSource
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.feature.reader.quote.selection.toRequest
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.core.ui.readertext.readerBlocks
import com.novelrealm.mobile.feature.reader.comment.composer.CommentComposerPanel
import com.novelrealm.mobile.feature.reader.page.ChapterPage
import com.novelrealm.mobile.feature.reader.page.ChapterPageContent
import com.novelrealm.mobile.feature.reader.page.NO_CHAPTER_ID
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.page.ReaderAdjacentLoading
import com.novelrealm.mobile.feature.reader.page.ReaderBackBar
import com.novelrealm.mobile.feature.reader.page.ReaderBarsContent
import com.novelrealm.mobile.feature.reader.page.ReaderBottomBar
import com.novelrealm.mobile.feature.reader.page.ReaderEmptyFooter
import com.novelrealm.mobile.feature.reader.page.ReaderLoading
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.page.ReaderTopBar
import com.novelrealm.mobile.feature.reader.page.Reflow
import com.novelrealm.mobile.feature.reader.page.opening
import com.novelrealm.mobile.feature.reader.page.readerPageInsets
import com.novelrealm.mobile.feature.reader.page.rememberReaderScreenState
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.feature.reader.passage.thread.PassageOverlayPanel
import com.novelrealm.mobile.feature.reader.quote.creation.QuoteChapter
import com.novelrealm.mobile.feature.reader.quote.creation.QuoteConfirmationBanner
import com.novelrealm.mobile.feature.reader.quote.creation.QuotePanel
import com.novelrealm.mobile.feature.reader.quote.toolbar.QuoteSelectionPanel
import com.novelrealm.mobile.feature.reader.style.ReaderSettingsSheet
import com.novelrealm.mobile.feature.reader.style.ReaderStyle
import com.novelrealm.mobile.feature.reader.style.rememberReaderStyle
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipe
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeLayout
import com.novelrealm.mobile.feature.reader.swipe.SwipeDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    navigation: ReaderNavigation,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory),
    appearance: NrAppearance = materialAppearance(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    appearance.ReaderContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                ReaderAction.Back -> navigation.onBack()
                is ReaderAction.CreateCard -> navigation.onCreateCard(action.source)
                is ReaderAction.OpenUser -> navigation.onOpenUser(action.userId)
                ReaderAction.SendTo -> uiState.chapterShare()?.let(navigation.onSendTo)
                else -> viewModel.onAction(action)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun NrAppearance.ReaderContent(
    uiState: ReaderUiState,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
    probe: ReaderProbe? = null,
) {
    val chapter = uiState.chapter
    val blocks = remember(chapter?.content) { chapter?.content?.let(::readerBlocks).orEmpty() }
    val chapterId = chapter?.id ?: NO_CHAPTER_ID
    val requested = chapterId == uiState.route.chapterId
    val block = if (requested) uiState.route.block else NO_BLOCK
    val comment = if (requested) uiState.route.commentId else NO_COMMENT

    QuotePanel(QuoteChapter(chapterId, blocks), onCreateCard = { text, range ->
        uiState.cardPassage(text)?.let { passage ->
            onAction(ReaderAction.CreateCard(CardSource(passage, chapterId = chapterId, anchor = range.toRequest())))
        }
    }) { quote ->
        val screen = rememberReaderScreenState(chapterId, quote, block, comment)
        val scope = rememberCoroutineScope()
        val onScreenAction: (ReaderAction) -> Unit = { action -> screen.act(action, scope, onAction) }

        probe?.let { SideEffect { it.onScreen(screen, onScreenAction) } }
        ReaderSurface(uiState, screen, onScreenAction, modifier)
    }
}

/** Handles on the screen the actions that only move the page or its chrome, and sends the others to [onAction]. */
private fun ReaderScreenState.act(action: ReaderAction, scope: CoroutineScope, onAction: (ReaderAction) -> Unit) {
    when (action) {
        ReaderAction.ToggleSettings -> chrome.toggleSettings()
        ReaderAction.CloseSettings -> chrome.closeSettings()
        is ReaderAction.Quote -> quote.selectParagraph(action.blockIndex)
        is ReaderAction.Seek -> scope.launch { seek(action.fraction) }
        is ReaderAction.UpdatePreferences, ReaderAction.ResetPreferences -> {
            beforeReflow = Reflow(page.topAnchor(), page.type)
            onAction(action)
        }
        else -> onAction(action)
    }
}

@Composable
private fun NrAppearance.ReaderSurface(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = rememberReaderStyle(uiState.preferences, this)

    ReaderEffect(uiState, screen, onAction, dark)
    Box(modifier.fillMaxSize()) {
        ReaderFrame(uiState, screen, style, onAction)

        if (uiState.chapter != null) ReaderOverlayPanel(uiState, screen, onAction, style)

        if (uiState.loadingAdjacent) style.appearance.ReaderAdjacentLoading()
    }
}

@Composable
private fun ReaderFrame(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    style: ReaderStyle,
    onAction: (ReaderAction) -> Unit,
) {
    val phase = readerPhase(uiState, onAction)
    val visible = screen.chrome.barsVisible && !screen.quote.presented
    val bars = ReaderBarsContent(uiState.book?.title ?: uiState.chapter?.displayTitle?.resolve().orEmpty(),
        chapterSubtitle(uiState), uiState.isFavorite, uiState.hasPrevious, uiState.hasNext,
        MaterialTheme.colorScheme.surface)
    val saved = if (uiState.isRead) FINISHED_PERCENT else uiState.initialPercent
    val bottomVisible = visible && !screen.chrome.pageCovered
    val frame = NrFrame.Immersive(
        background = style.background,
        topBar = {
            if (phase == NrPhase.Content) style.appearance.ReaderTopBar(visible, bars, onAction)
            else style.appearance.ReaderBackBar(bars.surface) { onAction(ReaderAction.Back) }
        },
        bottomBar = {
            if (phase == NrPhase.Content) {
                style.appearance.ReaderBottomBar(bottomVisible, bars, { screen.chapterPercent(saved) }, onAction)
            } else if (phase is NrPhase.Empty) {
                style.appearance.ReaderEmptyFooter(uiState.hasNext) { onAction(ReaderAction.OpenNext) }
            }
        },
    )

    val feedback = NrScreenFeedback(if (phase is NrPhase.Loading) NrPhase.Content else phase,
        notices = readerNotices(uiState, onAction), appearance = style.appearance)
    NrScreen(frame, feedback) { style.appearance.ReaderFrameContent(uiState, screen, style, onAction) }
}

@Composable
private fun NrAppearance.ReaderFrameContent(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    style: ReaderStyle,
    onAction: (ReaderAction) -> Unit,
) {
    val appearance = this

    if (uiState.isLoading) {
        ReaderLoading(owner = appearance)

        return
    }

    val pageState = if (screen.chrome.pageCovered) Lifecycle.State.STARTED else Lifecycle.State.RESUMED
    CompositionLocalProvider(
        LocalLifecycleOwner provides rememberLifecycleOwner(maxLifecycle = pageState),
        LocalContentColor provides style.foreground,
    ) {
        appearance.ReaderPageArea(uiState, screen, style, onAction)
    }

    if (screen.quote.presented) QuoteSelectionPanel(screen, uiState.preferences.inTextComments, owner = appearance)
}

private fun readerNotices(uiState: ReaderUiState, onAction: (ReaderAction) -> Unit): NrNoticeQueue {
    val entries = uiState.notices.map { NrNotice(it.id.toString(), it.message) }

    return NrNoticeQueue(entries) { id, _ -> onAction(ReaderAction.DismissNotice(id.toLong())) }
}

@Composable
private fun NrAppearance.ReaderPageArea(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    style: ReaderStyle,
    onAction: (ReaderAction) -> Unit,
) {
    val chapter = uiState.chapter ?: return
    val tap = { if (screen.quote.active) screen.quote.clear() else screen.chrome.toggleBars() }
    val barsLabel = stringResource(if (screen.chrome.barsVisible) R.string.reader_bar_hide_controls_description
        else R.string.reader_bar_show_controls_description)

    this.ChapterSwipeLayout(
        swipe = ChapterSwipe(
            enabled = !screen.chrome.pageCovered && !screen.quote.active,
            previous = uiState.previousChapter, next = uiState.nextChapter, foreground = style.foreground,
            onOpen = { onAction(if (it == SwipeDirection.PREVIOUS) ReaderAction.OpenPrevious
                else ReaderAction.OpenNext) },
        ),
        state = screen.swipe,
        modifier = Modifier.pointerInput(screen) { detectTapGestures(onTap = { tap() }) }.semantics {
            customActions = listOf(CustomAccessibilityAction(barsLabel) { screen.chrome.toggleBars(); true })
        },
    ) { offset ->
        ChapterPage(
            content = ChapterPageContent(chapter, uiState.nextChapter,
                PageDisplay(style, uiState.preferences.inTextComments, uiState.preferences.inTextReactions),
                uiState.isRead, uiState.preferences.fullscreen, uiState.opening(screen)),
            screen = screen, onAction = onAction,
            modifier = Modifier.fillMaxSize().then(offset).windowInsetsPadding(readerPageInsets(
                uiState.preferences.fullscreen)),
        )
    }
}

@Composable
private fun BoxScope.ReaderOverlayPanel(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onAction: (ReaderAction) -> Unit,
    style: ReaderStyle,
) {
    val appearance = style.appearance

    if (screen.chrome.settingsOpen) {
        appearance.ReaderSettingsSheet(prefs = uiState.preferences,
            onUpdate = { onAction(ReaderAction.UpdatePreferences(it)) },
            onReset = { onAction(ReaderAction.ResetPreferences) }, onDismiss = screen.chrome::closeSettings)
    }

    CommentComposerPanel(screen = screen)

    val display = PageDisplay(style, uiState.preferences.inTextComments, uiState.preferences.inTextReactions)
    PassageOverlayPanel(screen, display, onAction)

    QuoteConfirmationBanner(quote = screen.quote, policy = appearance.motion,
        onCreateCard = { onAction(ReaderAction.CreateCard(CardSource.of(it))) })
}

/** The card a message carries for the chapter read. */
private fun ReaderUiState.chapterShare(): MessageShareResponse? {
    val read = chapter ?: return null

    return MessageShareResponse(blockIndex = null, chapterId = read.id, chapterNumber = read.chapterNumber,
        coverUrl = book?.coverImageUrl, novelId = read.novelId, novelTitle = book?.title.orEmpty(), quoteId = null,
        quoteText = null, spoiler = false, spoilerHidden = false)
}

@Composable
private fun chapterSubtitle(uiState: ReaderUiState): String {
    val number = uiState.chapter?.chapterNumber ?: return ""

    return if (uiState.position == number) stringResource(R.string.reader_chapter_position_label, number,
        uiState.chapters.size) else stringResource(R.string.reader_chapter_number_label, number)
}
