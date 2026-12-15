package com.novelrealm.mobile.core.data.anchor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoredAnchorTest {

    @Test
    fun anAnchorCarriedByARouteReadsBackAsWritten() {
        val anchor = StoredAnchor(4, "a1", "b2", null, blockCount = 2, rangeHash = "c3", excerpt = "Une scène…")

        assertEquals(anchor, StoredAnchor.decode(anchor.encode()))
    }

    @Test
    fun aTextThatIsNoAnchorReadsAsNone() {
        assertNull(StoredAnchor.decode("block=4"))
        assertNull(StoredAnchor.decode(""))
    }

    @Test
    fun theAnchorOfACommentKeepsItsExcerptAndItsNeighbours() {
        val written = StoredAnchor(2, "a1", previousHash = "b2", nextHash = "c3", excerpt = "Alpha.")

        val anchor = StoredAnchor.of(annotationAnchor(9, 7, written))

        assertEquals(written, anchor)
        assertEquals(AnchorTrio("a1", "b2", "c3"), anchor.trio)
    }
}
