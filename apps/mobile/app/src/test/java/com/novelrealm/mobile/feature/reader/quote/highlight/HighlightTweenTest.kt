package com.novelrealm.mobile.feature.reader.quote.highlight

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightTweenTest {
    private val millis = 1_000_000L
    private val word = listOf(LineBox(0, Rect(0f, 0f, 50f, 20f)))
    private val phrase = listOf(LineBox(0, Rect(0f, 0f, 150f, 20f)))

    @Test
    fun aNewSelectionAppearsInPlaceWithoutGliding() {
        val tween = HighlightTween()
        tween.retarget(word, 0L, glide = true)

        assertFalse(tween.gliding(0L))
        assertEquals(word, tween.boxesAt(0L))
    }

    @Test
    fun aChangedSelectionGlidesFromWhatWasDrawnAndLandsOnItsTarget() {
        val tween = HighlightTween()
        tween.retarget(word, 0L, glide = true)
        tween.boxesAt(0L)
        tween.retarget(phrase, 10 * millis, glide = true)

        assertTrue(tween.gliding(20 * millis))
        assertEquals(word, tween.boxesAt(10 * millis))
        assertFalse(tween.gliding((10 + GLIDE_MILLIS) * millis))
        assertEquals(phrase, tween.boxesAt((10 + GLIDE_MILLIS) * millis))
    }

    @Test
    fun withoutMotionTheSelectionJumpsToItsTarget() {
        val tween = HighlightTween()
        tween.retarget(word, 0L, glide = false)
        tween.boxesAt(0L)
        tween.retarget(phrase, millis, glide = false)

        assertFalse(tween.gliding(millis))
        assertEquals(phrase, tween.boxesAt(millis))
    }

    @Test
    fun anEmptiedSelectionForgetsWhatItDrewSoThatTheNextOneGrowsAnew() {
        val tween = HighlightTween()
        tween.retarget(word, 0L, glide = true)
        tween.boxesAt(0L)
        tween.retarget(emptyList(), millis, glide = true)
        tween.retarget(phrase, 2 * millis, glide = true)

        assertFalse(tween.gliding(2 * millis))
        assertEquals(phrase, tween.boxesAt(2 * millis))
    }
}
