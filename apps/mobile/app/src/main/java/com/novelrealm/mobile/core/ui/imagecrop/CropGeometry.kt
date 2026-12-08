package com.novelrealm.mobile.core.ui.imagecrop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.max

internal const val MIN_ZOOM = 1f
internal const val MAX_ZOOM = 4f
internal const val DOUBLE_TAP_ZOOM = 2f

/** The decoded picture and the frame it is cropped to, both in pixels. */
internal data class CropBounds(val image: Size, val frame: Size) {

    /** The scale at which the picture just covers the frame, the zoom of 1. */
    val coverScale: Float get() = max(frame.width / image.width, frame.height / image.height)
}

/**
 * How the picture sits behind the frame: [zoom] multiplies the scale that covers the frame, and [offset] moves the
 * picture's centre away from the frame's centre, in pixels of the screen.
 */
internal data class CropTransform(val zoom: Float = MIN_ZOOM, val offset: Offset = Offset.Zero) {

    val zoomedIn: Boolean get() = zoom > MIN_ZOOM

    /** The zoom stays in its range and the picture always covers the whole frame. */
    fun clamped(bounds: CropBounds): CropTransform {
        val zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val scale = bounds.coverScale * zoom
        // Rounding can leave a picture that exactly covers the frame a hair smaller than it.
        val slackX = ((bounds.image.width * scale - bounds.frame.width) / 2).coerceAtLeast(0f)
        val slackY = ((bounds.image.height * scale - bounds.frame.height) / 2).coerceAtLeast(0f)
        val offset = Offset(offset.x.coerceIn(-slackX, slackX), offset.y.coerceIn(-slackY, slackY))

        return CropTransform(zoom, offset)
    }

    /** A pinch keeps the point under the fingers in place, then the pan moves the picture. */
    fun transformed(gesture: CropGesture, bounds: CropBounds): CropTransform {
        val zoom = (zoom * gesture.factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val applied = zoom / this.zoom
        val offset = gesture.centroid - (gesture.centroid - offset) * applied + gesture.pan

        return CropTransform(zoom, offset).clamped(bounds)
    }

    /** A double tap zooms in on the point tapped, or back out to the picture covering the frame. */
    fun toggled(tap: Offset, bounds: CropBounds): CropTransform =
        if (zoomedIn) CropTransform() else transformed(CropGesture(DOUBLE_TAP_ZOOM / zoom, tap), bounds)

    /** The region of the picture inside the frame, in pixels of the decoded picture. */
    fun region(bounds: CropBounds): Rect {
        val scale = bounds.coverScale * zoom
        val left = (bounds.image.width * scale / 2 - bounds.frame.width / 2 - offset.x) / scale
        val top = (bounds.image.height * scale / 2 - bounds.frame.height / 2 - offset.y) / scale
        val region = Rect(Offset(left, top), Size(bounds.frame.width / scale, bounds.frame.height / scale))

        return region.intersect(Rect(Offset.Zero, bounds.image))
    }

    fun isCloseTo(other: CropTransform): Boolean =
        abs(zoom - other.zoom) < EPSILON && (offset - other.offset).getDistance() < EPSILON
}

/** One step of a gesture: a zoom [factor] around [centroid], relative to the frame's centre, then a [pan]. */
internal data class CropGesture(val factor: Float, val centroid: Offset, val pan: Offset = Offset.Zero)

private const val EPSILON = 0.01f

/** The largest frame of [aspectRatio] that fits [viewport] with [margin] on every side, centred in it. */
internal fun frameSize(viewport: Size, margin: Float, aspectRatio: Float): Size {
    val width = minOf(viewport.width - 2 * margin, (viewport.height - 2 * margin) * aspectRatio).coerceAtLeast(0f)

    return Size(width, width / aspectRatio)
}
