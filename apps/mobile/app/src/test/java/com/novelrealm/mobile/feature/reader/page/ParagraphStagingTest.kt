package com.novelrealm.mobile.feature.reader.page

import org.junit.Assert.assertEquals
import org.junit.Test

class ParagraphStagingTest {

    // 60 characters a line, 360 pixels over glyphs of 0.6 × 10 pixels; 20 pixels a line, no gap between paragraphs.
    private val metrics = PageMetrics(screenHeight = 100f, lineWidth = 360f, fontSize = 10f, lineHeight = 20f,
        paragraphGap = 0f)

    @Test
    fun aBatchStopsAtTheParagraphThatFillsTheScreensAsked() {
        // Each paragraph of 120 characters takes two lines, 40 pixels: the third passes a screen of 100.
        val blocks = List(10) { "x".repeat(120) }

        assertEquals(3, paragraphsFilling(blocks, 0, metrics, screens = 1f))
        assertEquals(7, paragraphsFilling(blocks, 3, metrics, screens = 1.5f))
    }

    @Test
    fun aBatchTakesAtLeastOneParagraphEvenWithoutRoom() {
        val blocks = listOf("x".repeat(10_000), "y")

        assertEquals(1, paragraphsFilling(blocks, 0, metrics.copy(screenHeight = 0f)))
        assertEquals(2, paragraphsFilling(blocks, 1, metrics.copy(screenHeight = 0f)))
    }

    @Test
    fun aBatchNeverPassesTheEndOfTheChapter() {
        val blocks = List(3) { "court" }

        assertEquals(3, paragraphsFilling(blocks, 0, metrics, screens = 100f))
        assertEquals(3, paragraphsFilling(blocks, 3, metrics))
    }
}
