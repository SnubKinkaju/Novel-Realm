package com.novelrealm.mobile.feature.reader.quote.selection

import com.novelrealm.client.model.CreateQuoteRequest
import com.novelrealm.mobile.core.data.anchor.ChapterAnchors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The request that keeps a selection as a quote, with what the server checks against its own text. */
class QuoteRangeRequestTest {

    private val anchors = ChapterAnchors("Il pleut.\nSur la mer.\nAu matin.")

    @Test
    fun withoutTheHashesOfTheChapterOnlyTheOffsetsAreSent() {
        val request = QuoteRange.inBlock(1, 3, 7).toRequest(anchors = null)

        assertEquals(CreateQuoteRequest(blockIndex = 1, endOffset = 7, startOffset = 3), request)
    }

    @Test
    fun aQuoteOfOneParagraphSendsItsAnchorAndItsWordsWithoutTheSpacesAtItsEdges() {
        val request = QuoteRange.inBlock(1, 3, 7).toRequest(anchors)
        val anchor = anchors.anchorAt(1)

        assertEquals("la", request.text)
        assertEquals(anchor.textHash, request.textHash)
        assertEquals(anchor.previousHash, request.prevHash)
        assertEquals(anchor.nextHash, request.nextHash)
        assertNull(request.endBlockIndex)
        assertNull(request.rangeHash)
    }

    @Test
    fun aQuoteOverSeveralParagraphsSendsTheAnchorOfItsFirstParagraphAndTheHashOfItsRange() {
        val request = QuoteRange(QuotePosition(0, 3), QuotePosition(2, 2)).toRequest(anchors)

        assertEquals(listOf("pleut.", "Sur la mer.", "Au").joinToString("\n\n"), request.text)
        assertEquals(2, request.endBlockIndex)
        assertEquals(anchors.anchorAt(0).textHash, request.textHash)
        assertNull(request.prevHash)
        assertEquals(anchors.anchorAt(0).nextHash, request.nextHash)
        assertEquals(anchors.rangeHashOf(0, 2), request.rangeHash)
    }

    @Test
    fun aSelectionTheTextNoLongerHoldsIsSentByItsOffsetsOnly() {
        val request = QuoteRange.inBlock(1, 3, 7).toRequest(ChapterAnchors("Il pleut."))

        assertNull(request.textHash)
        assertNull(request.text)
    }
}
