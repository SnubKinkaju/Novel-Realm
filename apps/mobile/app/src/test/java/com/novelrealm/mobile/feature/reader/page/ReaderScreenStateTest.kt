package com.novelrealm.mobile.feature.reader.page

import androidx.compose.foundation.ScrollState
import com.novelrealm.mobile.feature.reader.swipe.ChapterSwipeState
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
    fun aQuoteAskedFromAThreadTakesTheTextOfItsBlock() {
        val screen = screenState(blocks = listOf("Premier.", "Second."))

        assertEquals(QuotedBlock(index = 0, text = "Premier."), screen.quotedBlock(0))
        assertEquals(QuotedBlock(index = 1, text = "Second."), screen.quotedBlock(1))
    }

    @Test
    fun aQuoteOfABlockOutsideTheChapterIsIgnored() {
        val screen = screenState(blocks = listOf("Premier."))

        assertNull(screen.quotedBlock(BLOCK))
    }

    private fun screenState(blocks: List<String>) = ReaderScreenState(
        chapterId = CHAPTER_ID,
        blocks = blocks,
        chrome = ReaderChromeState(),
        scroll = ScrollState(initial = 0),
        swipe = ChapterSwipeState(thresholdPx = 100f, maxTravelPx = 200f),
        focus = PassageFocus(),
    )
}
