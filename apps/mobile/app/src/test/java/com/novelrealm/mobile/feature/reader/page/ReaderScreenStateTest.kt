package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteViewModel
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeState
import com.novelrealm.mobile.testing.unusedApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 4
private const val CHAPTER_ID = 7L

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
    fun theReadingPercentIsUnknownUntilThePageIsLaidOut() {
        val screen = screenState(listOf("Premier.", "Second."))

        assertEquals(UNMEASURED_PERCENT, screen.percent)
        assertNull(screen.page.topAnchor())
    }

    @Test
    fun thePageKeepsTheQuoteOfItsChapterInItsGeometry() {
        val screen = screenState(listOf("Premier.", "Second."))

        assertSame(screen.page, screen.quote.layout.geometry)
        assertEquals(emptyList<Int>(), screen.page.shownBlocks)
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
        assertNull(progressFromScroll(previous = 100, current = 100, inDiscussion = false))
        assertNull(progressFromScroll(previous = 100, current = 90, inDiscussion = false))
        assertNull(progressFromScroll(previous = 60, current = 100, inDiscussion = true))
        assertNull(progressFromScroll(previous = UNMEASURED_PERCENT, current = 40, inDiscussion = false))
    }

    @Test
    fun readingTheLastLinesBeforeTheThreadStillFinishesTheChapter() {
        assertEquals(75, progressFromScroll(previous = 50, current = 75, inDiscussion = false))
        assertEquals(100, progressFromScroll(previous = 88, current = 100, inDiscussion = false))
    }

    @Test
    fun theScreenMadeAgainWhenTheCommunityArrivesLeavesThePageWhereItWas() {
        val screen = screenState(listOf("Premier.", "Second."))

        screen.placed = true

        val linked = ReaderScreenState(ChapterKeys(CHAPTER_ID, chapterId = 512), screen.quote, screen.chrome,
            screen.page, screen.swipe, PassageFocus())

        assertTrue(linked.placed)
    }

    private fun screenState(blocks: List<String>): ReaderScreenState {
        val viewModel = ChapterQuoteViewModel(CHAPTER_ID, QuoteRepository(FakeQuoteApi(), unusedApi()),
            AnchorRepository(FakeAnnotationAnchorApi()))
        val state = mutableStateOf(viewModel.uiState.value)
        val quote = QuoteSelectionState(blocks, state) { action ->
            viewModel.onAction(action)
            state.value = viewModel.uiState.value
        }

        return ReaderScreenState(
            keys = ChapterKeys(CHAPTER_ID),
            quote = quote,
            chrome = ReaderChromeState(),
            page = ChapterList(LazyListState(), blocks),
            swipe = ChapterSwipeState(thresholdPx = 100f, maxTravelPx = 200f),
            focus = PassageFocus(),
        )
    }
}
