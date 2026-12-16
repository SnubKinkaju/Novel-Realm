package com.novelrealm.mobile.core.data.quotecard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.language.localized
import com.novelrealm.mobile.core.data.startup.AppFolders
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val SHARE_LIMIT = 4_000_000L
private const val JPEG_QUALITY = 92

/**
 * The pages of a card, or an image, to send: [chapter] names the file, none for an image; [caption] travels as text
 * beside them, [target] is an app to send to directly.
 */
data class CardShipment(val pages: List<Bitmap>, val chapter: Int?, val caption: String, val target: String? = null)

/** [folders] are the app's folders as the start resolved them, which a screen opening a profile asks for again. */
class CardMediaRepository(
    private val context: Context,
    private val worker: CoroutineDispatcher,
    private val folders: AppFolders = AppFolders(context),
) {
    fun cards(account: String) = QuoteCardStore(
        File(folders.noBackup, "quote-cards"), File(folders.cache, "quote-card-photos"),
        File(folders.noBackup, "quote-card-styles"), account,
    )

    /** Read at each use in the app's chosen language, so a card is worded like the screen that makes it. */
    val resources: Resources get() = context.localized().resources

    suspend fun <T> prepare(block: () -> T): T = withContext(worker) { block() }

    /**
     * An image fitted in [IMAGE_SIDE] pixels. With [enlarge] false it keeps its own size when smaller, and comes down
     * only by halves when larger: what a member downloads or shares is the image as posted, not a blurred enlargement.
     */
    suspend fun image(data: Any, enlarge: Boolean = true): Bitmap? {
        val request = ImageRequest.Builder(context).data(data).size(IMAGE_SIDE, IMAGE_SIDE).scale(Scale.FIT)
            .precision(if (enlarge) Precision.EXACT else Precision.INEXACT).allowHardware(false)
            .bitmapConfig(Bitmap.Config.ARGB_8888).build()
        val result = context.imageLoader.execute(request) as? SuccessResult

        return result?.image?.toBitmap()
    }

    /** An image as a JPEG of at most [IMAGE_SIDE] pixels, for the server, which encodes it again. */
    suspend fun jpeg(data: Any): ByteArray? {
        val bitmap = image(data) ?: return null

        return prepare {
            ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
        }
    }

    /** The icon of an installed app, or null when it is not installed. */
    suspend fun appIcon(packageName: String): Bitmap? = prepare {
        try {
            context.packageManager.getApplicationIcon(packageName).toBitmap(ICON_SIDE, ICON_SIDE)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** The intent that sends every page: to [CardShipment.target] directly, else through the system chooser. */
    suspend fun share(shipment: CardShipment): Intent = prepare {
        val uris = shipment.pages.map { uriOf(shareFile(shareFolder(), it, shipment.chapter)) }
        val mime = if (uris.all { it.toString().endsWith(".png") }) MIME else "image/*"
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }

        send.setType(mime).putExtra(Intent.EXTRA_TEXT, shipment.caption).apply {
            clipData = ClipData.newUri(context.contentResolver, resources.getString(R.string.ui_card_clipboard_label),
                uris.first()).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }

            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        shipment.target?.let { send.setPackage(it) } ?: Intent.createChooser(send, null)
    }

    /** Puts the page in the clipboard as an image the other apps can paste. */
    suspend fun copy(bitmap: Bitmap, chapter: Int?) = prepare {
        val uri = uriOf(shareFile(shareFolder(), bitmap, chapter))
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: throw IOException("No clipboard")

        clipboard.setPrimaryClip(
            ClipData.newUri(context.contentResolver, resources.getString(R.string.ui_card_clipboard_label), uri))
    }

    /** Every page in the gallery, or the first page in the [document] the reader chose on Android 8 and 9. */
    suspend fun save(pages: List<Bitmap>, chapter: Int?, document: Uri?) = prepare {
        if (document == null) {
            pages.forEach { saveInGallery(it, chapter) }
        } else {
            writeImage(context.contentResolver, pages.first(), document)
        }
    }

    private fun shareFolder(): File {
        val folder = File(context.cacheDir, "quote-cards").apply { mkdirs() }
        val expires = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)
        folder.listFiles()?.filter { it.lastModified() < expires }?.forEach { it.delete() }

        return folder
    }

    private fun uriOf(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.cards", file)

    private fun saveInGallery(bitmap: Bitmap, chapter: Int?) {
        val name = filename(chapter)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, MIME)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/${resources.getString(R.string.app_name)}")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA,
                    File(legacyGallery(resources.getString(R.string.app_name)), name).absolutePath)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Insert failed")
        var complete = false

        try {
            writeImage(resolver, bitmap, uri)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val published = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }

                if (resolver.update(uri, published, null, null) != 1) throw IOException("Publish failed")
            }

            complete = true
        } finally {
            if (!complete) resolver.delete(uri, null, null)
        }
    }

    companion object {
        const val MIME = "image/png"
        private const val IMAGE_SIDE = 1920
        private const val ICON_SIDE = 96

        fun filename(chapter: Int?): String =
            "novel-realm-${chapter?.let { "ch$it-" }.orEmpty()}${UUID.randomUUID()}.png"
    }
}

private fun shareFile(folder: File, bitmap: Bitmap, chapter: Int?): File {
    var file = File(folder, CardMediaRepository.filename(chapter))

    try {
        file.outputStream().use { encode(bitmap, it) }

        if (file.length() <= SHARE_LIMIT) return file

        val jpeg = File(folder, "${file.nameWithoutExtension}.jpg")
        file.delete()
        file = jpeg
        file.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)) {
                throw IOException("Image encoding failed")
            }
        }

        return file
    } catch (failure: IOException) {
        file.delete()

        throw failure
    }
}

@Suppress("DEPRECATION")
private fun legacyGallery(folderName: String): File {
    val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), folderName)

    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Pictures directory unavailable")

    return folder
}

private fun writeImage(resolver: ContentResolver, bitmap: Bitmap, uri: Uri) {
    val stream = resolver.openOutputStream(uri) ?: throw IOException("Image stream unavailable")
    stream.use { encode(bitmap, it) }
}

private fun encode(bitmap: Bitmap, stream: OutputStream) {
    if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, stream)) throw IOException("Image encoding failed")
}
