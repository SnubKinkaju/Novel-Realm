package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.novelrealm.mobile.feature.reader.chapter.NO_COMMENT
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeState
import com.novelrealm.mobile.feature.reader.swipe.rememberChapterSwipeState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** The chapter id the chapter panels are keyed by before the first chapter is loaded. */
const val NO_CHAPTER_ID = 0L

const val UNMEASURED_PERCENT = -1

private const val FULL_PERCENT = 100

private const val HIGHLIGHT_MILLIS = 2600L

/**
 * The bars of the reader, its settings sheet, and the panels that cover the page. The bars start hidden, as Mihon's
 * menu does: they lay over the top of the text, which a chapter opens on.
 */
@Stable
class ReaderChromeState(barsVisible: Boolean = false, settingsOpen: Boolean = false) {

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
            restore = { ReaderChromeState(it[0], it[1]) },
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
 * Only a requested passage is measured: a plain opening has nothing to reach. [requestedComment] is a comment to show:
 * in the thread of the passage once the page reached it, or in the discussion under the chapter without a passage.
 */
@Stable
class PassageFocus(val requestedBlock: Int = NO_BLOCK, val requestedComment: Long = NO_COMMENT) {

    private var offsets by mutableStateOf(emptyMap<Int, Int>())

    var highlightedBlock by mutableIntStateOf(NO_BLOCK)
        private set

    /** The comment whose passage thread is to open now that the page shows its passage; taken once. */
    var threadComment by mutableLongStateOf(NO_COMMENT)
        private set

    fun reached() {
        if (requestedBlock >= 0) threadComment = requestedComment
    }

    fun threadOpened() {
        threadComment = NO_COMMENT
    }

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

/**
 * The state of the reader's interface for one chapter: the [blocks] of its text, the chrome, the scroll, the swipe and
 * the passage in focus.
 */
@Stable
class ReaderScreenState(
    val chapterId: Long,
    val quote: QuoteSelectionState,
    val chrome: ReaderChromeState,
    val scroll: ScrollState,
    val swipe: ChapterSwipeState,
    val focus: PassageFocus,
) {
    val blocks: List<String> get() = quote.blocks

    var textBottom by mutableIntStateOf(0)
    var discussionTop by mutableIntStateOf(0)

    internal var beforeReflow: ReaderPagePosition? = null
    var lastReadingPercent by mutableIntStateOf(UNMEASURED_PERCENT)
        private set
    val textScrollMax: Int get() = (textBottom - scroll.viewportSize).coerceAtLeast(0)

    /** The reading percentage, or [UNMEASURED_PERCENT] until the page is measured. */
    val percent: Int by derivedStateOf {
        if (textBottom == 0 || scroll.viewportSize == 0) UNMEASURED_PERCENT
        else readingPercent(scroll.value, textScrollMax)
    }

    private val inDiscussion: Boolean by derivedStateOf {
        discussionTop > 0 && scroll.viewportSize > 0 && scroll.value >= discussionTop - scroll.viewportSize
    }

    internal fun chapterPercent(saved: Int): Int =
        if (inDiscussion) lastReadingPercent.takeUnless { it == UNMEASURED_PERCENT } ?: saved else percent

    fun recordReadingScroll(previousOffset: Int) {
        val measured = discussionTop > 0 && scroll.viewportSize > 0

        if (!measured || chrome.pageCovered || quote.active) return

        progressFromTextScroll(previousOffset, scroll.value, textScrollMax, discussionTop - scroll.viewportSize)
            ?.let { lastReadingPercent = it }
    }

    suspend fun seek(fraction: Float) {
        scroll.scrollTo((fraction.coerceIn(0f, 1f) * textScrollMax).roundToInt())

        if (textScrollMax > 0) lastReadingPercent = percent
    }

    /** The block to quote, or `null` when the index lies outside the chapter. */
    fun quotedBlock(index: Int): Int? = index.takeIf { it in blocks.indices }
}

/** The share of the page scrolled, in percent; a page that fits on screen counts as read to its end. */
fun readingPercent(scrollValue: Int, scrollMax: Int): Int = when {
    scrollMax == Int.MAX_VALUE -> UNMEASURED_PERCENT
    scrollMax <= 0 -> FULL_PERCENT
    else -> (scrollValue.toLong() * FULL_PERCENT / scrollMax).toInt().coerceIn(0, FULL_PERCENT)
}

/** Rounds up so that [readingPercent] reads the restored offset back as the same percent, not one below. */
fun scrollForPercent(percent: Int, scrollMax: Int): Int =
    ((percent.coerceIn(0, FULL_PERCENT).toLong() * scrollMax + FULL_PERCENT - 1) / FULL_PERCENT).toInt()

/** A fling into the discussion can cross the end of the text without the reader having finished the chapter. */
internal fun progressFromTextScroll(previous: Int, current: Int, textEnd: Int, firstCommentVisible: Int): Int? =
    if (textEnd > 0 && previous < textEnd && current < firstCommentVisible) readingPercent(current, textEnd) else null

@Composable
fun rememberReaderScreenState(
    chapterId: Long, quote: QuoteSelectionState, requestedBlock: Int, requestedComment: Long = NO_COMMENT,
): ReaderScreenState {
    val chrome = rememberReaderChromeState()
    val scroll = key(chapterId) { rememberScrollState() }
    val swipe = rememberChapterSwipeState()
    val focus = remember(chapterId) { PassageFocus(requestedBlock, requestedComment) }

    return remember(chapterId, quote, chrome, scroll, swipe, focus) {
        ReaderScreenState(chapterId, quote, chrome, scroll, swipe, focus)
    }
}

/** A paragraph and fractional offset survive text reflow after rotation or a font change. */
internal data class ReaderPagePosition(val block: Int, val fraction: Float, val pixels: Int) {
    fun offset(screen: ReaderScreenState): Int? {
        val paragraph = screen.quote.layout.paragraphs.getOrNull(block) ?: return pixels

        return paragraph.bounds.takeIf { it.height > 0f }?.let { bounds ->
            (bounds.top + bounds.height * fraction).roundToInt().coerceAtLeast(0)
        }
    }

    companion object {
        fun capture(screen: ReaderScreenState): ReaderPagePosition {
            val pixels = screen.scroll.value
            val layout = screen.quote.layout
            val index = layout.nearestParagraph(pixels.toFloat())
            val fallback = ReaderPagePosition(-1, 0f, pixels)
            val bounds = index?.let { layout.paragraphs[it].bounds } ?: return fallback

            return if (bounds.height > 0f && pixels.toFloat() in bounds.top..bounds.bottom) {
                ReaderPagePosition(index, (pixels - bounds.top) / bounds.height, pixels)
            } else fallback
        }
    }
}

internal class ReaderPageVisit(var position: ReaderPagePosition? = null, var initialized: Boolean = false)

@Composable
internal fun rememberReaderPageVisit(screen: ReaderScreenState): ReaderPageVisit = key(screen.chapterId) {
    val saver = listSaver<ReaderPageVisit, Number>(
        save = { visit ->
            val position = if (visit.initialized) ReaderPagePosition.capture(screen) else visit.position
            position?.let { listOf(it.block, it.fraction, it.pixels) }.orEmpty()
        },
        restore = { values ->
            ReaderPageVisit(values.takeIf { it.isNotEmpty() }?.let {
                ReaderPagePosition(it[0].toInt(), it[1].toFloat(), it[2].toInt())
            })
        },
    )

    rememberSaveable(saver = saver) { ReaderPageVisit() }
}
