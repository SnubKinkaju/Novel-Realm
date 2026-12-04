package com.novelrealm.mobile.ui.reader.chapter.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.local.ReaderPreferences
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.displayTitle
import com.novelrealm.mobile.ui.gif.GifPickerState
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.reader.appearance.ReaderStyle
import com.novelrealm.mobile.ui.reader.appearance.rememberReaderStyle
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderBarsActions
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderBarsContent
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderBottomBar
import com.novelrealm.mobile.ui.reader.chapter.controls.ReaderTopBar
import com.novelrealm.mobile.ui.reader.chapter.overlay.ChapterSocialState
import com.novelrealm.mobile.ui.reader.chapter.overlay.ReaderSheets
import com.novelrealm.mobile.ui.reader.chapter.overlay.ReaderSheetsContent
import com.novelrealm.mobile.ui.reader.chapter.page.BlockHighlight
import com.novelrealm.mobile.ui.reader.chapter.page.ChapterPage
import com.novelrealm.mobile.ui.reader.chapter.page.ChapterPageContent
import com.novelrealm.mobile.ui.reader.chapter.page.PageDisplay
import com.novelrealm.mobile.ui.reader.chapter.session.ReaderUiState
import com.novelrealm.mobile.ui.reader.chapter.swipe.ChapterSwipe
import com.novelrealm.mobile.ui.reader.chapter.swipe.ChapterSwipeArea
import kotlinx.coroutines.delay

private const val HIGHLIGHT_FADE_MILLIS = 600
private const val REACTION_ERROR_MILLIS = 4_000L

private val ReactionErrorBottomGap = 88.dp

data class ReaderLayoutContent(
    val reading: ReaderUiState,
    val preferences: ReaderPreferences,
    val social: ChapterSocialState,
    val layers: ReaderLayers,
    val gifPicker: GifPickerState,
)

@Composable
fun ReaderLayout(
    content: ReaderLayoutContent,
    screen: ReaderScreenState,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
) {
    val style = rememberReaderStyle(content.preferences)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(style.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = actions.page.onSurfaceTap,
            ),
    ) {
        ReaderPageArea(content = content, screen = screen, actions = actions, style = style)
        ReaderControls(reading = content.reading, screen = screen, actions = actions.bars)
        content.social.passages.reactionError?.let { message ->
            ReactionErrorBanner(
                message = message,
                onDismiss = actions.page.onReactionErrorShown,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        ReaderSheets(
            content = ReaderSheetsContent(
                settingsOpen = screen.chrome.settingsOpen,
                preferences = content.preferences,
                social = content.social,
                gifPicker = content.gifPicker,
            ),
            actions = actions.sheets,
        )
    }
}

@Composable
private fun ReaderPageArea(
    content: ReaderLayoutContent,
    screen: ReaderScreenState,
    actions: ReaderActions,
    style: ReaderStyle,
) {
    val reading = content.reading
    val chapter = reading.chapter
    val error = reading.error
    val highlightAlpha by animateFloatAsState(
        targetValue = if (screen.focus.highlightedBlock >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = HIGHLIGHT_FADE_MILLIS),
        label = "highlightAlpha",
    )

    val highlight = BlockHighlight(block = screen.focus.highlightedBlock, alpha = highlightAlpha)

    when {
        reading.isLoading -> LoadingScreen()
        error != null -> EmptyScreen(message = error, actionLabel = "Retour", onAction = actions.bars.onBack)
        chapter != null -> ChapterSwipeArea(
            swipe = ChapterSwipe(
                enabled = !content.layers.coversPage,
                previous = reading.previousChapter,
                next = reading.nextChapter,
                foreground = style.foreground,
                onOpen = actions.onOpenChapter,
            ),
            state = screen.swipe,
        ) { offset ->
            ChapterPage(
                content = content.pageContent(chapter, style, highlight),
                actions = actions.page,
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
private fun BoxScope.ReaderControls(
    reading: ReaderUiState,
    screen: ReaderScreenState,
    actions: ReaderBarsActions,
) {
    val chrome = screen.chrome
    val bars = ReaderBarsContent(
        title = reading.chapter?.displayTitle.orEmpty(),
        subtitle = chapterSubtitle(reading),
        percent = screen.percent,
        isFavorite = reading.isFavorite,
        settingsOpen = chrome.settingsOpen,
        hasPrevious = reading.hasPrevious,
        hasNext = reading.hasNext,
    )

    ReaderTopBar(
        visible = chrome.barsVisible,
        content = bars,
        actions = actions,
        modifier = Modifier.align(Alignment.TopCenter),
    )
    ReaderBottomBar(
        visible = chrome.barsVisible && !chrome.settingsOpen,
        content = bars,
        actions = actions,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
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

private fun ReaderLayoutContent.pageContent(
    chapter: ChapterDetailDto,
    style: ReaderStyle,
    highlight: BlockHighlight,
): ChapterPageContent = ChapterPageContent(
    chapter = chapter,
    previous = reading.previousChapter,
    next = reading.nextChapter,
    comments = social.comments,
    activity = social.passages.activity,
    orphanedComments = social.passages.orphanedComments,
    display = PageDisplay(
        style = style,
        showInTextComments = preferences.inTextComments,
        showInTextReactions = preferences.inTextReactions,
    ),
    highlight = highlight,
)

private fun chapterSubtitle(reading: ReaderUiState): String = buildString {
    append("Chapitre ${reading.chapter?.chapterNumber ?: ""}")
    if (reading.position > 0) {
        append(" · ${reading.position}/${reading.chapters.size}")
    }
}
