package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteViewModel
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeState
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 4
private const val CHAPTER_ID = 7L
private const val WAIT_MILLIS = 1_000L

class ReaderScreenStateTest {

    @Test
    fun aPanelCoversThePageUntilItCloses() {
        val chrome = ReaderChromeState()

        chrome.cover()
        assertTrue(chrome.pageCovered)

        chrome.uncover()
        assertFalse(chrome.pageCovered)
    }

    @Test
    fun twoPanelsCoverThePageUntilBothClose() {
        val chrome = ReaderChromeState()

        chrome.cover()
        chrome.cover()
        chrome.uncover()

        assertTrue(chrome.pageCovered)
    }

    @Test
    fun theSettingsCoverThePageWhileTheyAreOpen() {
        val chrome = ReaderChromeState()

        chrome.toggleSettings()
        assertTrue(chrome.pageCovered)

        chrome.closeSettings()
        assertFalse(chrome.pageCovered)
    }

    @Test
    fun theReadingPercentIsUnknownUntilThePageIsMeasured() {
        assertEquals(UNMEASURED_PERCENT, readingPercent(scrollValue = 0, scrollMax = Int.MAX_VALUE))
        assertEquals(100, readingPercent(scrollValue = 0, scrollMax = 0))
        assertEquals(25, readingPercent(scrollValue = 250, scrollMax = 1000))
    }

    @Test
    fun aRestoredPercentReadsBackAsTheSamePercent() {
        val misses = listOf(733, 1000, 2399, 48_611).flatMap { scrollMax ->
            (0..100).filter { readingPercent(scrollForPercent(it, scrollMax), scrollMax) != it }
        }

        assertEquals(emptyList<Int>(), misses)
    }

    @Test
    fun onlyTheFirstOffsetOfABlockIsKept() = runTest {
        val focus = PassageFocus(requestedBlock = BLOCK)

        focus.recordOffset(BLOCK, 300)
        focus.recordOffset(BLOCK, 120)

        assertEquals(300, focus.awaitOffset(BLOCK))
    }

    @Test
    fun withoutARequestedPassageNoOffsetIsKept() = runTest {
        val focus = PassageFocus()

        focus.recordOffset(BLOCK, 300)

        assertNull(withTimeoutOrNull(WAIT_MILLIS) { focus.awaitOffset(BLOCK) })
    }

    @Test
    fun quotingFromAThreadSelectsItsTextUntilTheReaderDismissesIt() {
        val screen = screenState(blocks = listOf("Premier.", "Second."))

        screen.quotedBlock(1)?.let(screen.quote::selectParagraph)
        assertEquals("Second.", screen.quote.range?.textIn(screen.blocks))

        screen.quote.clear()
        assertFalse(screen.quote.active)
    }

    @Test
    fun aQuoteOfABlockOutsideTheChapterIsIgnored() {
        val screen = screenState(blocks = listOf("Premier."))

        screen.quotedBlock(BLOCK)?.let(screen.quote::selectParagraph)
        assertFalse(screen.quote.active)
    }

    @Test
    fun scrollingInlineCommentsAfterAJumpNeverFinishesTheChapter() {
        assertNull(progressFromTextScroll(650, 700, textEnd = 400, firstCommentVisible = 470))
        assertNull(progressFromTextScroll(650, 400, textEnd = 400, firstCommentVisible = 470))
        assertNull(progressFromTextScroll(350, 500, textEnd = 400, firstCommentVisible = 470))
        assertNull(progressFromTextScroll(0, 100, textEnd = 0, firstCommentVisible = 50))
    }

    @Test
    fun readingTheLastLinesBeforeTheThreadStillFinishesTheChapter() {
        assertEquals(75, progressFromTextScroll(200, 300, textEnd = 400, firstCommentVisible = 470))
        assertEquals(100, progressFromTextScroll(350, 405, textEnd = 400, firstCommentVisible = 470))
    }

    @Test
    fun aReflowRestoresTheSamePartOfTheParagraph() {
        val screen = screenState(listOf("First", "Second"))
        val paragraphs = screen.quote.layout.paragraphs
        paragraphs[0].bounds = Rect(0f, 15f, 300f, 60f)
        paragraphs[1].bounds = Rect(0f, 80f, 300f, 160f)
        screen.scroll.dispatchRawDelta(100f)

        val position = ReaderPagePosition.capture(screen)

        paragraphs[1].bounds = Rect(0f, 120f, 180f, 320f)
        assertEquals(170, position.offset(screen))
    }

    private fun screenState(blocks: List<String>): ReaderScreenState {
        val viewModel = ChapterQuoteViewModel(CHAPTER_ID, QuoteRepository(FakeQuoteApi(), unusedApi()))
        val state = mutableStateOf(viewModel.uiState.value)
        val quote = QuoteSelectionState(blocks, state) { action ->
            viewModel.onAction(action)
            state.value = viewModel.uiState.value
        }

        return ReaderScreenState(
            chapterId = CHAPTER_ID,
            quote = quote,
            chrome = ReaderChromeState(),
            scroll = ScrollState(initial = 0),
            swipe = ChapterSwipeState(thresholdPx = 100f, maxTravelPx = 200f),
            focus = PassageFocus(),
        )
    }
}
