package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterTextLayoutTest {
    private val layout = ChapterTextLayout(3).apply {
        paragraphs[0].bounds = Rect(8f, -100f, 280f, -20f)
        paragraphs[1].bounds = Rect(8f, 20f, 280f, 80f)
        paragraphs[2].bounds = Rect(8f, 140f, 280f, 200f)
    }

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
}
