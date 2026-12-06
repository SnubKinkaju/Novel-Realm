package com.novelrealm.mobile.core.ui.emoji.reaction

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

private val WINDOW = IntSize(1080, 2400)
private val POPUP = IntSize(800, 150)
private val MARGINS = PopupMargins(gap = 20, edge = 20, minTop = 180)
private val ANCHOR_BOUNDS = IntRect(0, 0, 1080, 2400)

class ReactionPopupPositionProviderTest {

    private fun position(anchor: ReactionAnchor?, bounds: IntRect = ANCHOR_BOUNDS) =
        ReactionPopupPositionProvider(anchor, MARGINS).calculatePosition(bounds, WINDOW, LayoutDirection.Ltr, POPUP)

    @Test
    fun sitsAboveTheTouchedLineCentredOnTheFinger() {
        assertEquals(IntOffset(140, 1000 - 35 - 20 - 150), position(ReactionAnchor(540, 1000, 35)))
    }

    @Test
    fun staysInsideTheWindowNearItsEdges() {
        assertEquals(20, position(ReactionAnchor(50, 1000, 35)).x)
        assertEquals(1080 - 800 - 20, position(ReactionAnchor(1060, 1000, 35)).x)
    }

    @Test
    fun goesBelowWhenTheTopBarLeavesNoRoom() {
        assertEquals(300 + 35 + 20, position(ReactionAnchor(540, 300, 35)).y)
    }

    @Test
    fun withoutAnchorPointsAtTheComposableThatHoldsIt() {
        val pill = IntRect(left = 900, top = 1500, right = 1000, bottom = 1548)

        assertEquals(IntOffset(1080 - 800 - 20, 1500 - 20 - 150), position(anchor = null, bounds = pill))
    }
}
