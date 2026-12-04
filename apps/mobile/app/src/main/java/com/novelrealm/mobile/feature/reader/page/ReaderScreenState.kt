package com.novelrealm.mobile.ui.reader.chapter.screen

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.novelrealm.mobile.ui.reader.chapter.overlay.ChapterSocialState
import com.novelrealm.mobile.ui.reader.chapter.page.NO_BLOCK
import com.novelrealm.mobile.ui.reader.chapter.swipe.ChapterSwipeState
import com.novelrealm.mobile.ui.reader.chapter.swipe.rememberChapterSwipeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** The chapter id the chapter ViewModels are keyed by before the first chapter is loaded. */
const val NO_CHAPTER_ID = 0L

const val UNMEASURED_PERCENT = -1

private const val FULL_PERCENT = 100

private const val HIGHLIGHT_MILLIS = 2600L

/** What the reader can show above the page, from the topmost down. */
enum class ReaderLayer {
    COMMENT_GIF_PICKER,
    PASSAGE_GIF_PICKER,
    SETTINGS,
    COMMENT_COMPOSER,
    QUOTE_COMPOSER,
    PASSAGE_THREAD,
}

data class ReaderLayers(
    val commentGifPicker: Boolean = false,
    val passageGifPicker: Boolean = false,
    val settings: Boolean = false,
    val commentComposer: Boolean = false,
    val quoteComposer: Boolean = false,
    val passageThread: Boolean = false,
) {

    /** The layer a tap on the page closes first: the GIF picker lies over the composer that opened it. */
    val topmost: ReaderLayer?
        get() = when {
            commentGifPicker -> ReaderLayer.COMMENT_GIF_PICKER
            passageGifPicker -> ReaderLayer.PASSAGE_GIF_PICKER
            settings -> ReaderLayer.SETTINGS
            commentComposer -> ReaderLayer.COMMENT_COMPOSER
            quoteComposer -> ReaderLayer.QUOTE_COMPOSER
            passageThread -> ReaderLayer.PASSAGE_THREAD
            else -> null
        }

    /** Whether a panel covers the page: its own gestures win over the chapter swipe, and the system bars stay. */
    val coversPage: Boolean
        get() = settings || commentComposer || quoteComposer || passageThread

    companion object {
        fun of(settingsOpen: Boolean, social: ChapterSocialState): ReaderLayers = ReaderLayers(
            commentGifPicker = social.comments.gifPickerOpen,
            passageGifPicker = social.passages.gifPickerOpen,
            settings = settingsOpen,
            commentComposer = social.comments.composerOpen,
            quoteComposer = social.quote.blockIndex != null,
            passageThread = social.passages.threadBlock != null,
        )
    }
}

@Stable
class ReaderChromeState(barsVisible: Boolean = true, settingsOpen: Boolean = false) {

    var barsVisible by mutableStateOf(barsVisible)
        private set

    var settingsOpen by mutableStateOf(settingsOpen)
        private set

    fun toggleBars() {
        barsVisible = !barsVisible
    }

    fun hideBars() {
        barsVisible = false
    }

    fun toggleSettings() {
        settingsOpen = !settingsOpen
    }

    fun closeSettings() {
        settingsOpen = false
    }

    companion object {
        val Saver: Saver<ReaderChromeState, Any> = listSaver(
            save = { listOf(it.barsVisible, it.settingsOpen) },
            restore = { ReaderChromeState(barsVisible = it[0], settingsOpen = it[1]) },
        )
    }
}

@Stable
class PassageFocus {

    private var offsets by mutableStateOf(emptyMap<Int, Int>())

    var highlightedBlock by mutableIntStateOf(NO_BLOCK)
        private set

    /** The last passage whose thread was open: its sheet still quotes it while sliding away. */
    var lastThreadBlock = NO_BLOCK
        private set

    /** Keeps the first offset of a block, measured while the page is at its top: it is then its scroll target. */
    fun recordOffset(index: Int, y: Int) {
        if (index !in offsets) offsets = offsets + (index to y)
    }

    suspend fun awaitOffset(index: Int): Int = snapshotFlow { offsets[index] }.filterNotNull().first()

    suspend fun highlight(index: Int) {
        highlightedBlock = index
        delay(HIGHLIGHT_MILLIS)
        highlightedBlock = NO_BLOCK
    }

    fun trackThreadBlock(threadBlock: Int?) {
        if (threadBlock != null) lastThreadBlock = threadBlock
    }
}

@Stable
class ReaderScreenState(
    val chrome: ReaderChromeState,
    val scroll: ScrollState,
    val swipe: ChapterSwipeState,
    val focus: PassageFocus,
) {

    /** The reading percentage, or [UNMEASURED_PERCENT] until the page is measured. */
    val percent: Int by derivedStateOf { readingPercent(scroll.value, scroll.maxValue) }
}

/** The share of the page scrolled, in percent; a page that fits on screen counts as read to its end. */
fun readingPercent(scrollValue: Int, scrollMax: Int): Int = when {
    scrollMax == Int.MAX_VALUE -> UNMEASURED_PERCENT
    scrollMax <= 0 -> FULL_PERCENT
    else -> (scrollValue * FULL_PERCENT.toFloat() / scrollMax).toInt().coerceIn(0, FULL_PERCENT)
}

@Composable
fun rememberReaderScreenState(chapterId: Long?): ReaderScreenState {
    val chrome = rememberSaveable(saver = ReaderChromeState.Saver) { ReaderChromeState() }
    val scroll = rememberScrollState()
    val swipe = rememberChapterSwipeState()
    val focus = remember(chapterId) { PassageFocus() }

    return remember(chrome, scroll, swipe, focus) { ReaderScreenState(chrome, scroll, swipe, focus) }
}
