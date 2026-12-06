package com.novelrealm.mobile.core.data.composer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Turns a picture of the gallery into the JPEG the draft keeps: upright, at most [MAX_EDGE] pixels on its long edge,
 * on white where it was transparent. The server encodes it again; this only keeps the upload small.
 */
class DraftImageEncoder(private val context: Context, private val folder: File,
    private val worker: CoroutineDispatcher) {
    suspend fun encode(uri: Uri): DraftImage? = withContext(worker) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            decode(uri, bounds)

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
            val decoded = decode(uri, options) ?: return@withContext null

            write(upright(decoded, rotation(uri)))
        } catch (_: IOException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun decode(uri: Uri, options: BitmapFactory.Options): Bitmap? =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

    private fun rotation(uri: Uri): Int = context.contentResolver.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> QUARTER
            ExifInterface.ORIENTATION_ROTATE_180 -> HALF_TURN
            ExifInterface.ORIENTATION_ROTATE_270 -> THREE_QUARTERS
            else -> 0
        }
    } ?: 0

    private fun upright(bitmap: Bitmap, degrees: Int): Bitmap {
        val scale = minOf(1f, MAX_EDGE.toFloat() / max(bitmap.width, bitmap.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(degrees.toFloat())
        }

        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun write(bitmap: Bitmap): DraftImage {
        val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(opaque).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, 0f, 0f, null)
        }

        folder.mkdirs()

        val file = File(folder, "${UUID.randomUUID()}.jpg")
        file.outputStream().use { opaque.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }

        return DraftImage(file.path, opaque.width, opaque.height)
    }

    private companion object {
        const val MAX_EDGE = 2048
        const val QUALITY = 85
        const val QUARTER = 90
        const val HALF_TURN = 180
        const val THREE_QUARTERS = 270

        fun sampleSize(width: Int, height: Int): Int {
            var sample = 1

            while (max(width, height) / (sample * 2) >= MAX_EDGE) sample *= 2

            return sample
        }
    }
}
