package com.novelrealm.mobile.core.data.synccover

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext

private const val JPEG_QUALITY = 90

/**
 * The image a member picked for a cover, as the server keeps it: its own bytes when they are a JPEG, PNG or WebP of at
 * most 2 MB, which hash to the same name on every device; any other image, a HEIC photo or a larger one, as a JPEG of
 * it at most 1920 pixels on a side, so that the sync carries it too.
 */
class PickedCover(
    private val context: Context,
    private val media: CardMediaRepository,
    private val io: CoroutineContext,
) {

    /** The bytes of the cover at [image], or null when it cannot be read as an image. */
    suspend fun bytes(image: Uri): ByteArray? {
        val raw = withContext(io) { read(image) }

        return when {
            raw == null -> null
            CustomCovers.isSyncable(raw) -> raw
            else -> jpeg(image)
        }
    }

    private suspend fun jpeg(image: Uri): ByteArray? {
        val bitmap = media.image(image, enlarge = false) ?: return null

        return withContext(io) {
            ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
        }
    }

    private fun read(image: Uri): ByteArray? = try {
        context.contentResolver.openInputStream(image)?.use { it.readAtMost(MAX_COVER_BYTES + 1) }
    } catch (_: FileNotFoundException) {
        null
    }
}

/** The first [limit] bytes of the stream at most, so that a photo of 40 MB is never read whole. */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))

        if (read < 0) break

        out.write(buffer, 0, read)
    }

    return out.toByteArray()
}
