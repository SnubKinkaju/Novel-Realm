package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeState
import com.novelrealm.mobile.feature.reader.swipe.rememberChapterSwipeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** The chapter id the chapter panels are keyed by before the first chapter is loaded. */
const val NO_CHAPTER_ID = 0L

const val UNMEASURED_PERCENT = -1

private const val FULL_PERCENT = 100

private const val HIGHLIGHT_MILLIS = 2600L

/** The bars of the reader, its settings sheet, and the panels that cover the page. */
@Stable
class ReaderChromeState(barsVisible: Boolean = true, settingsOpen: Boolean = false) {

    var barsVisible by mutableStateOf(barsVisible)
        private set

    var settingsOpen by mutableStateOf(settingsOpen)
        private set

    private var coveringPanels by mutableIntStateOf(0)

    /** Whether a panel covers the page: its own gestures win over the chapter swipe, and the system bars stay. */
    val pageCovered: Boolean
        get() = settingsOpen || coveringPanels > 0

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

    fun cover() {
        coveringPanels += 1
    }

    fun uncover() {
        coveringPanels = (coveringPanels - 1).coerceAtLeast(0)
    }

    companion object {
        val Saver: Saver<ReaderChromeState, Any> = listSaver(
            save = { listOf(it.barsVisible, it.settingsOpen) },
            restore = { ReaderChromeState(barsVisible = it[0], settingsOpen = it[1]) },
        )
    }
}

@Composable
fun rememberReaderChromeState(): ReaderChromeState =
    rememberSaveable(saver = ReaderChromeState.Saver) { ReaderChromeState() }

/**
 * A panel of the chapter covers the page while it is open. A GIF picker does not: it lies over the composer that
 * opened it, which already does.
 */
@Composable
fun CoverPageEffect(covering: Boolean, chrome: ReaderChromeState) {
    DisposableEffect(covering, chrome) {
        if (covering) chrome.cover()
        onDispose { if (covering) chrome.uncover() }
    }
}

/**
 * The passage the reader came for, as a quote or a notification names it, and the offsets that let the page reach it.
 * Only a requested passage is measured: a plain opening has nothing to reach.
 */
@Stable
class PassageFocus(val requestedBlock: Int = NO_BLOCK) {

    private var offsets by mutableStateOf(emptyMap<Int, Int>())

    var highlightedBlock by mutableIntStateOf(NO_BLOCK)
        private set

    /** Keeps the first offset of a block, measured while the page is at its top: it is then its scroll target. */
    fun recordOffset(index: Int, y: Int) {
        if (requestedBlock >= 0 && index !in offsets) offsets = offsets + (index to y)
    }

    suspend fun awaitOffset(index: Int): Int = snapshotFlow { offsets[index] }.filterNotNull().first()

    suspend fun highlight(index: Int) {
        highlightedBlock = index
        delay(HIGHLIGHT_MILLIS)
        highlightedBlock = NO_BLOCK
    }
}

/** A block of the chapter the reader asked to quote, with its text. */
data class QuotedBlock(val index: Int, val text: String)

/**
 * The state of the reader's interface for one chapter: the [blocks] of its text, the chrome, the scroll, the swipe and
 * the passage in focus.
 */
@Stable
class ReaderScreenState(
    val chapterId: Long,
    val blocks: List<String>,
    val chrome: ReaderChromeState,
    val scroll: ScrollState,
    val swipe: ChapterSwipeState,
    val focus: PassageFocus,
) {

    /** The reading percentage, or [UNMEASURED_PERCENT] until the page is measured. */
    val percent: Int by derivedStateOf { readingPercent(scroll.value, scroll.maxValue) }

    /** The block to quote, or `null` when the index lies outside the chapter. */
    fun quotedBlock(index: Int): QuotedBlock? = blocks.getOrNull(index)?.let { text -> QuotedBlock(index, text) }
}

/** The share of the page scrolled, in percent; a page that fits on screen counts as read to its end. */
fun readingPercent(scrollValue: Int, scrollMax: Int): Int = when {
    scrollMax == Int.MAX_VALUE -> UNMEASURED_PERCENT
    scrollMax <= 0 -> FULL_PERCENT
    else -> (scrollValue * FULL_PERCENT.toFloat() / scrollMax).toInt().coerceIn(0, FULL_PERCENT)
}

@Composable
fun rememberReaderScreenState(chapterId: Long, blocks: List<String>, requestedBlock: Int): ReaderScreenState {
    val chrome = rememberReaderChromeState()
    val scroll = rememberScrollState()
    val swipe = rememberChapterSwipeState()
    val focus = remember(chapterId) { PassageFocus(requestedBlock) }

    return remember(chapterId, blocks, chrome, scroll, swipe, focus) {
        ReaderScreenState(chapterId, blocks, chrome, scroll, swipe, focus)
    }
}
