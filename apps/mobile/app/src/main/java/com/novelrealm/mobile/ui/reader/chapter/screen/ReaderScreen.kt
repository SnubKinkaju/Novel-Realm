package com.novelrealm.mobile.ui.reader.chapter.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.ui.reader.chapter.page.NO_BLOCK
import com.novelrealm.mobile.ui.reader.chapter.page.readerBlocks

data class ReaderRoute(
    val novelId: Long,
    val chapterId: Long,
    /** The block to reach and highlight on opening, as a quote or a passage comment notification asks. */
    val highlightBlock: Int = NO_BLOCK,
    /** Scrolls to the chapter discussion on opening, as a chapter comment notification asks. */
    val openComments: Boolean = false,
)

data class ReaderNavigation(
    val onBack: () -> Unit,
    val onOpenUser: (Long) -> Unit = {},
)

@Composable
fun ReaderScreen(
    route: ReaderRoute,
    navigation: ReaderNavigation,
    modifier: Modifier = Modifier,
    viewModels: ReaderViewModels = readerViewModels(route),
) {
    val reading by viewModels.reader.state.collectAsState()
    val preferences by viewModels.preferences.preferences.collectAsState()
    val gifPicker by viewModels.gifPicker.state.collectAsState()
    val chapterId = reading.chapter?.id
    val chapterViewModels = chapterViewModels(chapterId ?: NO_CHAPTER_ID)
    val social = chapterViewModels.collectSocialState()
    val screen = rememberReaderScreenState(chapterId)
    val layers = ReaderLayers.of(screen.chrome.settingsOpen, social)
    val chapterText = reading.chapter?.content
    val blocks = remember(chapterText) { chapterText?.let(::readerBlocks).orEmpty() }
    screen.focus.trackThreadBlock(social.passages.threadBlock)

    val actions = rememberReaderActions(
        targets = ReaderActionTargets(viewModels, chapterViewModels, screen),
        inputs = ReaderActionInputs(route, navigation, layers, blocks),
    )
    ReaderEffects(
        input = ReaderEffectsInput(reading, route, preferences.reader, layers),
        screen = screen,
        onScrollPercent = viewModels.reader::onScrollPercent,
    )
    ReaderLayout(
        content = ReaderLayoutContent(reading, preferences.reader, social, layers, gifPicker),
        screen = screen,
        actions = actions,
        modifier = modifier,
    )
}
