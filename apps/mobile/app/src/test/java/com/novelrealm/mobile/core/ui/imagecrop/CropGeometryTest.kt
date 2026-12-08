package com.novelrealm.mobile.core.ui.imagecrop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CropGeometryTest {

    // A landscape photo of 2000 x 1000 behind a square frame of 500: covering it takes a scale of 0.5.
    private val bounds = CropBounds(Size(2000f, 1000f), Size(500f, 500f))

    @Test
    fun atTheFirstZoomThePictureCoversTheFrameAndTheCentreIsKept() {
        val region = CropTransform().region(bounds)

        assertEquals(0.5f, bounds.coverScale)
        assertRect(Rect(500f, 0f, 1500f, 1000f), region)
    }

    @Test
    fun thePictureCanNeverLeaveAGapInsideTheFrame() {
        val dragged = CropTransform().transformed(CropGesture(1f, Offset.Zero, Offset(5000f, 5000f)), bounds)

        assertEquals(Offset(250f, 0f), dragged.offset)
        assertRect(Rect(0f, 0f, 1000f, 1000f), dragged.region(bounds))
    }

    @Test
    fun aPictureOfTheFrameShapeStaysPutDespiteRounding() {
        val exact = CropBounds(Size(1500f, 693f), Size(1027.4f, 474.6588f))
        val dragged = CropTransform().transformed(CropGesture(1f, Offset.Zero, Offset(0f, 40f)), exact)

        assertEquals(0f, dragged.offset.y, TOLERANCE)
    }

    @Test
    fun theZoomStaysBetweenCoveringTheFrameAndFourTimes() {
        val shrunk = CropTransform().transformed(CropGesture(0.2f, Offset.Zero), bounds)
        val grown = CropTransform().transformed(CropGesture(10f, Offset.Zero), bounds)

        assertEquals(MIN_ZOOM, shrunk.zoom)
        assertEquals(MAX_ZOOM, grown.zoom)
        assertEquals(250f, grown.region(bounds).width, TOLERANCE)
    }

    @Test
    fun aPinchKeepsThePointUnderTheFingersInPlace() {
        val pinched = CropTransform().transformed(CropGesture(2f, Offset(100f, 0f)), bounds)

        assertEquals(Offset(-100f, 0f), pinched.offset)
        assertRect(Rect(850f, 250f, 1350f, 750f), pinched.region(bounds))
    }

    @Test
    fun aDoubleTapZoomsInThenBackToCoveringTheFrame() {
        val zoomed = CropTransform().toggled(Offset.Zero, bounds)
        val back = zoomed.toggled(Offset.Zero, bounds)

        assertEquals(DOUBLE_TAP_ZOOM, zoomed.zoom)
        assertTrue(zoomed.zoomedIn)
        assertFalse(back.zoomedIn)
        assertTrue(back.isCloseTo(CropTransform()))
    }

    @Test
    fun theFrameIsTheLargestOfItsShapeThatFitsWithItsMargin() {
        val banner = frameSize(Size(1080f, 2000f), margin = 40f, aspectRatio = 2f)
        val circle = frameSize(Size(2000f, 1080f), margin = 40f, aspectRatio = 1f)

        assertEquals(Size(1000f, 500f), banner)
        assertEquals(Size(1000f, 1000f), circle)
    }

    @Test
    fun theOutputKeepsTheRatioOfTheFrame() {
        assertEquals(500, CropTarget(3f, circle = false, outputWidth = 1500).outputHeight)
        assertEquals(400, CropTarget(1f, circle = true, outputWidth = 400).outputHeight)
    }

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, TOLERANCE)
        assertEquals(expected.top, actual.top, TOLERANCE)
        assertEquals(expected.right, actual.right, TOLERANCE)
        assertEquals(expected.bottom, actual.bottom, TOLERANCE)
    }

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
