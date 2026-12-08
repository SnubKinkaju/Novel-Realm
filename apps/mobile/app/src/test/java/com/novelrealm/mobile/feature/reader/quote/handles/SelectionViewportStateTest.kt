package com.novelrealm.mobile.feature.reader.quote.handles

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteUiState
import com.novelrealm.mobile.feature.reader.quote.selection.FakePageGeometry
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteBoundary
import com.novelrealm.mobile.feature.reader.quote.selection.QuotePosition
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteSelectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionViewportStateTest {
    private val quote = QuoteSelectionState(listOf("One", "Two", "Three"), mutableStateOf(ChapterQuoteUiState())) {}
    private val geometry = FakePageGeometry(mapOf(0 to Rect(0f, 60f, 320f, 130f), 2 to Rect(0f, 250f, 320f, 400f)),
        shift = 100f)
    private val viewport = SelectionViewportState(quote, LazyListState()).apply {
        bounds = Rect(0f, 20f, 320f, 220f)
        quote.layout.geometry = geometry
    }

    @Test
    fun aKnobOnTheLastLineKeepsItsWholeTouchTargetInsideTheWindow() {
        val handle = SelectionHandle(QuoteBoundary.END, Rect(318f, 166f, 318f, 187f))
        val target = handle.target(radius = 8f, touchRadius = 24f, viewport.bounds)

        assertEquals(Rect(272f, 152f, 320f, 200f), target)
        assertNull(handle.copy(caret = Rect(20f, 220f, 20f, 242f)).target(8f, 24f, viewport.bounds))
    }

    @Test
    fun aLongPressFindsTheParagraphUnderTheFingerThroughTheScrolledPage() {
        assertEquals(2 to Offset(40f, 20f), viewport.paragraphUnder(Offset(40f, 150f)))
        assertNull(viewport.paragraphUnder(Offset(40f, 80f)))
    }

    @Test
    fun aStationaryFingerScrollsFasterNearerTheEdgeAndStopsInTheMiddle() {
        assertEquals(-12f, viewport.scrollDistance(0f, 40f, 12f), 0f)
        assertEquals(-6f, viewport.scrollDistance(20f, 40f, 12f), 0f)
        assertEquals(0f, viewport.scrollDistance(100f, 40f, 12f), 0f)
        assertEquals(6f, viewport.scrollDistance(180f, 40f, 12f), 0f)
        assertEquals(12f, viewport.scrollDistance(220f, 40f, 12f), 0f)
    }

    @Test
    fun theAccessibleHandleStepsOverPunctuationAndIntoTheNextParagraph() {
        val words = listOf("One word.", "Two words")
        val first = QuoteRange.inBlock(0, 0, 3)
        val extended = requireNotNull(first.byWord(words, QuoteBoundary.END, forward = true))

        assertEquals("One word", extended.textIn(words))
        assertEquals(QuotePosition(1, 3), extended.byWord(words, QuoteBoundary.END, forward = true)?.end)
        assertEquals(first, extended.byWord(words, QuoteBoundary.END, forward = false))
    }

    @Test
    fun scrollingStopsAtTheChapterTextBeforeTheHeadingAndTheDiscussion() {
        geometry.bounds = mapOf(0 to Rect(0f, 156f, 320f, 198f), 2 to Rect(0f, 210f, 320f, 282f))

        assertEquals(-4f, viewport.scrollDistance(0f, 40f, 12f), 0f)
        assertEquals(2f, viewport.scrollDistance(200f, 40f, 12f), 0f)
    }

    @Test
    fun beforeTheListLaysOutTheEndsOfTheTextTheHandleScrollsOn() {
        geometry.bounds = mapOf(1 to Rect(0f, 200f, 320f, 260f))

        assertEquals(-12f, viewport.scrollDistance(0f, 40f, 12f), 0f)
        assertEquals(12f, viewport.scrollDistance(220f, 40f, 12f), 0f)
    }
}
