package com.novelrealm.mobile.core.designsystem.reorder

import org.junit.Assert.assertEquals
import org.junit.Test

class ReorderMathTest {
    private val slots = (0..4).map { ReorderSlot(index = it, top = it * 108, size = 100) }

    private fun others(dragged: Int) = slots.filter { it.index != dragged }

    @Test
    fun aRowHeldStillOrMovedLessThanHalfANeighbourKeepsItsPlace() {
        assertEquals(1, reorderTarget(1, top = 108f, size = 100, slots = others(1)))
        assertEquals(1, reorderTarget(1, top = 108f + 57f, size = 100, slots = others(1)))
        assertEquals(1, reorderTarget(1, top = 108f - 57f, size = 100, slots = others(1)))
    }

    @Test
    fun aRowDraggedDownPassesANeighbourOnceItsBottomEdgeCrossesThatNeighboursCenter() {
        assertEquals(2, reorderTarget(1, top = 108f + 59f, size = 100, slots = others(1)))
        assertEquals(3, reorderTarget(1, top = 108f + 167f, size = 100, slots = others(1)))
    }

    @Test
    fun aRowDraggedUpPassesANeighbourOnceItsTopEdgeCrossesThatNeighboursCenter() {
        assertEquals(2, reorderTarget(3, top = 324f - 59f, size = 100, slots = others(3)))
        assertEquals(0, reorderTarget(3, top = 0f, size = 100, slots = others(3)))
    }

    @Test
    fun aFastDragThatCrossesSeveralRowsInOneEventLandsPastAllOfThem() {
        assertEquals(4, reorderTarget(0, top = 440f, size = 100, slots = others(0)))
    }

    @Test
    fun movingARowShiftsTheRowsBetweenItsOldAndNewPlaces() {
        assertEquals(listOf("b", "c", "a", "d"), listOf("a", "b", "c", "d").moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), listOf("a", "b", "c", "d").moved(3, 0))
        assertEquals(listOf("a", "b"), listOf("a", "b").moved(1, 1))
        assertEquals(listOf("a", "b"), listOf("a", "b").moved(0, 5))
    }

    @Test
    fun theListScrollsOnlyNearAnEdgeAndFasterTheDeeperTheRowGoes() {
        val edges = ReorderEdges(start = 0f, end = 1000f, threshold = 100f)

        assertEquals(0f, autoScrollStep(top = 400f, bottom = 500f, edges = edges, maxStep = 20f), 0.001f)
        assertEquals(10f, autoScrollStep(top = 850f, bottom = 950f, edges = edges, maxStep = 20f), 0.001f)
        assertEquals(20f, autoScrollStep(top = 950f, bottom = 1050f, edges = edges, maxStep = 20f), 0.001f)
        assertEquals(-10f, autoScrollStep(top = 50f, bottom = 150f, edges = edges, maxStep = 20f), 0.001f)
    }
}
