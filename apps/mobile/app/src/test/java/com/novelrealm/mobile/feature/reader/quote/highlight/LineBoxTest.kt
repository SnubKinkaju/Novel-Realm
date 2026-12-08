package com.novelrealm.mobile.feature.reader.quote.highlight

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class LineBoxTest {
    private val firstLine = LineBox(0, Rect(40f, 0f, 200f, 20f))

    @Test
    fun aLineInBothSelectionsGlidesBetweenItsBoxes() {
        val wider = LineBox(0, Rect(40f, 0f, 300f, 20f))

        assertEquals(listOf(LineBox(0, Rect(40f, 0f, 250f, 20f))), tweenBoxes(listOf(firstLine), listOf(wider), 0.5f))
    }

    @Test
    fun aLineGainedBelowGrowsFromItsStart() {
        val second = LineBox(1, Rect(0f, 30f, 120f, 50f))
        val boxes = tweenBoxes(listOf(firstLine), listOf(firstLine, second), 0.25f)

        assertEquals(listOf(firstLine, LineBox(1, Rect(0f, 30f, 30f, 50f))), boxes)
    }

    @Test
    fun aLineGainedAboveGrowsFromItsEnd() {
        val above = LineBox(-1, Rect(100f, -30f, 300f, -10f))
        val boxes = tweenBoxes(listOf(firstLine), listOf(above, firstLine), 0.5f)

        assertEquals(LineBox(-1, Rect(200f, -30f, 300f, -10f)), boxes.first())
    }

    @Test
    fun aLineLostShrinksTowardsTheRestOfTheSelection() {
        val second = LineBox(1, Rect(0f, 30f, 120f, 50f))
        val boxes = tweenBoxes(listOf(firstLine, second), listOf(firstLine), 0.5f)

        assertEquals(LineBox(1, Rect(0f, 30f, 60f, 50f)), boxes.last())
    }

    @Test
    fun theEndOfTheWayOrANewSelectionIsTheTargetItself() {
        val target = listOf(LineBox(3, Rect(0f, 90f, 80f, 110f)))

        assertEquals(target, tweenBoxes(listOf(firstLine), target, 1f))
        assertEquals(target, tweenBoxes(emptyList(), target, 0.1f))
    }
}
