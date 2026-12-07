package com.novelrealm.mobile.core.ui.imagecrop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The type of every cropped picture. */
const val CROPPED_IMAGE_TYPE = "image/jpeg"

// A picture is decoded no larger than this on its longer side: enough for a 4x zoom on a phone, far from the memory
// a 50-megapixel photo would take at full size.
private const val MAX_SOURCE_SIDE = 2048
private const val JPEG_QUALITY = 90
private const val CROP_FOLDER = "image-crops"
private const val CROP_LIFETIME_DAYS = 1L

/**
 * What a crop is for: the frame's [aspectRatio], its width over its height, drawn as a circle when [circle], and the
 * [outputWidth] of the picture it makes, in pixels.
 */
data class CropTarget(val aspectRatio: Float, val circle: Boolean, val outputWidth: Int) {

    val outputHeight: Int get() = (outputWidth / aspectRatio).roundToInt()
}

/** A cropped picture: its JPEG [bytes], and [preview], the local address of the same file. */
class CroppedImage(val bytes: ByteArray, val preview: String)

internal sealed interface CropSource {

    data object Loading : CropSource

    data class Ready(val bitmap: Bitmap) : CropSource {
        val image: ImageBitmap = bitmap.asImageBitmap()
    }

    data object Unreadable : CropSource
}

/**
 * Coil decodes [model], a local address or a URL, sampled down to [MAX_SOURCE_SIDE] and turned upright by its EXIF
 * orientation, into a software bitmap a canvas can draw from.
 */
internal suspend fun loadCropSource(context: Context, model: Any): CropSource {
    val request = ImageRequest.Builder(context).data(model).size(MAX_SOURCE_SIDE).scale(Scale.FIT)
        .precision(Precision.INEXACT).allowHardware(false).bitmapConfig(Bitmap.Config.ARGB_8888).build()
    val result = context.imageLoader.execute(request) as? SuccessResult

    return result?.image?.toBitmap()?.let(CropSource::Ready) ?: CropSource.Unreadable
}

/** Draws [region] of the picture at the size of [target] and writes it as a JPEG in the cache; null when that fails. */
internal suspend fun Bitmap.cropped(context: Context, region: Rect, target: CropTarget,
    dispatcher: CoroutineDispatcher = Dispatchers.IO): CroppedImage? = withContext(dispatcher) {
    val output = createBitmap(target.outputWidth, target.outputHeight)
    val source = android.graphics.Rect(region.left.roundToInt(), region.top.roundToInt(), region.right.roundToInt(),
        region.bottom.roundToInt())
    val canvas = Canvas(output)
    canvas.drawBitmap(this@cropped, source, RectF(0f, 0f, output.width.toFloat(), output.height.toFloat()),
        Paint(Paint.FILTER_BITMAP_FLAG))

    try {
        writeCrop(File(context.cacheDir, CROP_FOLDER), output)
    } catch (_: IOException) {
        null
    } finally {
        output.recycle()
    }
}

private fun writeCrop(folder: File, output: Bitmap): CroppedImage {
    val expired = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(CROP_LIFETIME_DAYS)
    folder.mkdirs()
    folder.listFiles()?.filter { it.lastModified() < expired }?.forEach(File::delete)

    val file = File(folder, "${UUID.randomUUID()}.jpg")
    file.outputStream().use { stream ->
        val encoded = output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)

        if (!encoded) throw IOException("JPEG encoding failed")
    }

    return CroppedImage(file.readBytes(), Uri.fromFile(file).toString())
}
