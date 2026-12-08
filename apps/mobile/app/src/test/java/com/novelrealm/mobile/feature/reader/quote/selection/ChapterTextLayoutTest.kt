package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterTextLayoutTest {
    private val geometry = FakePageGeometry(mapOf(
        0 to Rect(8f, -100f, 280f, -20f),
        1 to Rect(8f, 20f, 280f, 80f),
        2 to Rect(8f, 140f, 280f, 200f),
    ))

    private val layout = ChapterTextLayout(4).apply { geometry = this@ChapterTextLayoutTest.geometry }

    @Test
    fun picksTheNearestTextAcrossAReactionRowOrParagraphGap() {
        assertEquals(1, layout.nearestParagraph(95f))
        assertEquals(2, layout.nearestParagraph(120f))
    }

    @Test
    fun theFirstAndLastLinesOfEachParagraphBelongToItsText() {
        assertEquals(1, layout.nearestParagraph(20f))
        assertEquals(1, layout.nearestParagraph(80f))
        assertEquals(2, layout.nearestParagraph(140f))
    }

    @Test
    fun draggingIntoTheHeadingOrDiscussionKeepsTheNearestParagraph() {
        assertEquals(0, layout.nearestParagraph(-200f))
        assertEquals(2, layout.nearestParagraph(400f))
        assertNull(ChapterTextLayout(0).nearestParagraph(0f))
    }

    @Test
    fun aParagraphOffScreenHasNoBoundsAndNoCaret() {
        val hidden = layout.paragraphs[3]

        assertFalse(hidden.shown)
        assertEquals(Rect.Zero, hidden.bounds)
        assertNull(layout.caret(QuotePosition(3, 0), QuoteBoundary.START))
    }

    @Test
    fun aTouchFindsTheParagraphUnderItAndThePointInItsText() {
        assertEquals(1 to Offset(12f, 30f), layout.paragraphUnder(Offset(20f, 50f)))
        assertNull(layout.paragraphUnder(Offset(20f, 100f)))
    }
}

/** A page that shows the paragraphs of [bounds] where it says, with no text layout. */
internal class FakePageGeometry(var bounds: Map<Int, Rect>, override var shift: Float = 0f) : PageGeometry {
    override val shownBlocks: List<Int> get() = bounds.keys.sorted()

    override fun textLayout(block: Int): TextLayoutResult? = null

    override fun textBounds(block: Int): Rect? = bounds[block]
}
