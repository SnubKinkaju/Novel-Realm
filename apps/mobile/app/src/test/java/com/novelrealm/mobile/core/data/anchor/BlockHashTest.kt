package com.novelrealm.mobile.core.data.anchor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockHashTest {

    private val vectors = AnchorVectors.read()

    @Test
    fun everyBlockOfTheGoldenVectorsHashesAsOnTheServer() {
        assertTrue(vectors.chapters.any { it.hashes.isNotEmpty() })
        vectors.chapters.forEach { assertEquals(it.name, it.hashes, it.blocks.map(::blockHash)) }
    }

    @Test
    fun everyTextOfTheGoldenVectorsHashesAsOnTheServer() {
        assertTrue(vectors.texts.isNotEmpty())
        vectors.texts.forEach { text -> assertEquals(text.name, text.hash, blockHash(text.text)) }
    }

    @Test
    fun everyRangeOfTheGoldenVectorsHashesTheHashesOfItsBlocks() {
        val ranges = vectors.chapters.flatMap { chapter -> chapter.ranges.map { range -> chapter to range } }

        assertTrue(ranges.isNotEmpty())
        ranges.forEach { (chapter, range) ->
            val hashes = chapter.hashes.subList(range.first, range.last + 1)

            assertEquals("${chapter.name} ${range.first}-${range.last}", range.hash, rangeHash(hashes))
        }
    }

    @Test
    fun runsOfAsciiWhitespaceCollapseToOneSpace() {
        assertEquals(blockHash("The dragon wakes"), blockHash(" The \t dragon\r\n\u000B wakes\u000C"))
    }

    @Test
    fun noBreakAndIdeographicSpacesAreNotSpacing() {
        assertNotEquals(blockHash("The dragon wakes"), blockHash("The\u00A0dragon wakes"))
        assertNotEquals(blockHash("The\u3000dragon"), blockHash("The\u3000\u3000dragon"))
    }

    @Test
    fun aHashIsSixteenLowercaseHexadecimalCharacters() {
        assertTrue(Regex("[0-9a-f]{16}").matches(blockHash("Un paragraphe.")))
    }
}
