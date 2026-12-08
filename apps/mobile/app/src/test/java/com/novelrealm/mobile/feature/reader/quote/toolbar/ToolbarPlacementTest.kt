package com.novelrealm.mobile.feature.reader.quote.toolbar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarPlacementTest {
    private val spacing = ToolbarSpacing(gap = 12f, clearanceBelow = 28f, edgeMargin = 12f)
    private val area = Size(400f, 800f)
    private val toolbar = IntSize(200, 40)

    @Test
    fun theToolbarSitsAboveTheSelectionCentredOnIt() {
        val placement = spacing.place(caret(150f, 300f), caret(250f, 340f), area, toolbar)

        assertEquals(ToolbarPlacement(Offset(100f, 248f), above = true), placement)
    }

    @Test
    fun withoutRoomAboveItGoesBelowTheEndHandle() {
        val placement = spacing.place(caret(150f, 20f), caret(250f, 60f), area, toolbar)

        assertEquals(ToolbarPlacement(Offset(100f, 108f), above = false), placement)
    }

    @Test
    fun itKeepsItsMarginFromEitherSideOfTheScreen() {
        assertEquals(12f, spacing.place(caret(0f, 300f), caret(10f, 300f), area, toolbar).offset.x)
        assertEquals(188f, spacing.place(caret(390f, 300f), caret(400f, 300f), area, toolbar).offset.x)
    }

    @Test
    fun aToolbarWiderThanTheRoomBetweenTheMarginsIsCentred() {
        val placement = spacing.place(caret(0f, 300f), caret(10f, 300f), Size(210f, 800f), toolbar)

        assertEquals(5f, placement.offset.x)
    }

    private fun caret(x: Float, top: Float) = Rect(x, top, x, top + 20f)
}
