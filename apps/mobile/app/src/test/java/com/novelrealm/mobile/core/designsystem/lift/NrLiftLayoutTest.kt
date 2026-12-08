package com.novelrealm.mobile.core.designsystem.lift

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val GAP = 10f

class NrLiftLayoutTest {
    private val safe = Rect(0f, 100f, 1000f, 2100f)
    private val menu = Size(600f, 500f)

    @Test
    fun theElementGrowsAndIsCentredAcrossTheScreen() {
        val placement = placeLift(LiftFrame(tile(top = 600f), safe, menu, GAP))

        assertEquals(400f * LIFT_SCALE, placement.card.width, 0.01f)
        assertEquals(500f * LIFT_SCALE, placement.card.height, 0.01f)
        assertEquals(safe.center.x, placement.card.center.x, 0.01f)
    }

    @Test
    fun theMenuOpensUnderTheElementWhenThereIsRoom() {
        val placement = placeLift(LiftFrame(tile(top = 300f), safe, menu, GAP))

        assertTrue(placement.menuBelow)
        assertEquals(placement.card.bottom + GAP, placement.menu.top, 0.01f)
    }

    @Test
    fun theMenuOpensAboveAnElementNearTheBottom() {
        val placement = placeLift(LiftFrame(tile(top = 1550f), safe, menu, GAP))

        assertFalse(placement.menuBelow)
        assertEquals(placement.card.top - GAP, placement.menu.bottom, 0.01f)
        assertTrue(placement.menu.top >= safe.top)
    }

    @Test
    fun aTallElementShrinksSoThatItAndItsMenuFit() {
        val short = Rect(0f, 100f, 1000f, 1100f)
        val placement = placeLift(LiftFrame(tile(top = 300f), short, menu, GAP))

        assertTrue(placement.menu.bottom <= short.bottom + 0.01f)
        assertTrue(placement.card.top >= short.top - 0.01f)
    }

    @Test
    fun aHalfHiddenElementShowsOnlyItsShownPartAtHome() {
        val origin = tile(top = 1800f)
        val lift = NrLift("card", origin, Rect(origin.left, origin.top, origin.right, 2000f))
        val clip = liftClip(lift, Size(500f, 625f), travel = 0f)

        assertEquals(Rect(0f, 0f, 500f, 250f), clip)
    }

    @Test
    fun aRisenElementShowsWhole() {
        val origin = tile(top = 1800f)
        val lift = NrLift("card", origin, Rect(origin.left, origin.top, origin.right, 2000f))

        assertEquals(Rect(0f, 0f, 500f, 625f), liftClip(lift, Size(500f, 625f), travel = 1.08f))
    }

    private fun tile(top: Float) = Rect(Offset(50f, top), Size(400f, 500f))
}
