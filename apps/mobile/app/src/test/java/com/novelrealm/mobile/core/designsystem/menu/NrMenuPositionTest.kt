package com.novelrealm.mobile.core.designsystem.menu

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class NrMenuPositionTest {
    private val position = NrMenuPosition(8)
    private val window = IntSize(320, 600)
    private val menu = IntSize(160, 200)

    @Test
    fun theCompactMenuOverlapsTheAnchorLikeTheOverflowButtonInMihon() {
        assertEquals(196.dp, MenuGeometry.width)
        assertEquals(DpOffset(8.dp, (-56).dp), MenuGeometry.offset)
    }

    @Test
    fun theEndAlignedMenuOpensAboveANearbyBottomEdge() {
        assertEquals(IntOffset(132, 322), position.calculatePosition(IntRect(240, 530, 292, 580), window,
            LayoutDirection.Ltr, menu))
    }

    @Test
    fun theRtlAnchorUsesItsLeftEdgeAndStaysInsideTheMonitor() {
        assertEquals(IntOffset(12, 72), position.calculatePosition(IntRect(12, 12, 60, 64), window,
            LayoutDirection.Rtl, menu))
        assertEquals(IntOffset(8, 72), position.calculatePosition(IntRect(0, 12, 48, 64), window,
            LayoutDirection.Ltr, menu))
    }
}
