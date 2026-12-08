package com.novelrealm.mobile.core.ui.imagecrop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialColors

/** The picture behind the frame: outside the frame it is dimmed, inside it is what the crop keeps. */
@Composable
internal fun CropCanvas(image: ImageBitmap, circle: Boolean, crop: ImageCropState) {
    val gestures = Modifier.onSizeChanged { crop.resize(it.toSize()) }.pointerInput(crop) {
        detectTransformGestures { centroid, pan, zoom, _ ->
            val gesture = CropGesture(zoom, centroid - size.toSize().center, pan)
            crop.change { transform, bounds -> transform.transformed(gesture, bounds) }
        }
    }.pointerInput(crop) {
        detectTapGestures(onDoubleTap = { tap ->
            crop.change { transform, bounds -> transform.toggled(tap - size.toSize().center, bounds) }
        })
    }

    Box(Modifier.fillMaxSize().clipToBounds().then(gestures), contentAlignment = Alignment.Center) {
        crop.bounds?.let { bounds -> CropPicture(image, bounds) { crop.transform } }
        CropFrame(circle) { crop.bounds?.frame }
    }
}

/** The picture being cropped, its frame of [aspectRatio], and the frame's [margin] in pixels. */
@Stable
internal class ImageCropState(private val image: Size, private val aspectRatio: Float, private val margin: Float) {
    var transform by mutableStateOf(CropTransform())
    private var viewport by mutableStateOf(Size.Zero)

    val bounds: CropBounds?
        get() = CropBounds(image, frameSize(viewport, margin, aspectRatio)).takeIf { it.frame.minDimension > 0f }

    val moved: Boolean get() = !transform.isCloseTo(CropTransform())

    fun resize(size: Size) {
        viewport = size
        change { transform, bounds -> transform.clamped(bounds) }
    }

    fun change(step: (CropTransform, CropBounds) -> CropTransform) {
        bounds?.let { transform = step(transform, it) }
    }
}

@Composable
internal fun rememberImageCropState(image: ImageBitmap, aspectRatio: Float): ImageCropState {
    val margin = with(LocalDensity.current) { NrSpace.lg.toPx() }

    return remember(image, aspectRatio, margin) {
        ImageCropState(Size(image.width.toFloat(), image.height.toFloat()), aspectRatio, margin)
    }
}

@Composable
private fun CropPicture(image: ImageBitmap, bounds: CropBounds, transform: () -> CropTransform) {
    val shown = with(LocalDensity.current) { (bounds.image * bounds.coverScale).toDpSize() }

    Image(image, null, Modifier.requiredSize(shown).graphicsLayer {
        val current = transform()
        scaleX = current.zoom
        scaleY = current.zoom
        translationX = current.offset.x
        translationY = current.offset.y
    }, contentScale = ContentScale.FillBounds)
}

@Composable
private fun CropFrame(circle: Boolean, frame: () -> Size?) {
    val colors = materialColors()
    val stroke = with(LocalDensity.current) { NrLayout.hairline.toPx() }

    Canvas(Modifier.fillMaxSize()) {
        val size = frame() ?: return@Canvas
        val window = Rect(center - Offset(size.width / 2, size.height / 2), size)
        val dimmed = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, this@Canvas.size))
            addWindow(window, circle)
        }

        drawPath(dimmed, colors.overlay)
        drawWindowOutline(window, circle, colors.onMedia, stroke)
    }
}

private fun Path.addWindow(window: Rect, circle: Boolean) {
    if (circle) addOval(window) else addRect(window)
}

private fun DrawScope.drawWindowOutline(window: Rect, circle: Boolean, color: Color, width: Float) {
    if (circle) drawOval(color, window.topLeft, window.size, style = Stroke(width))
    else drawRect(color, window.topLeft, window.size, style = Stroke(width))
}
