package com.novelrealm.mobile.core.data.quotecard

import android.graphics.Bitmap
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.TimeUnit

internal const val PNG_QUALITY = 100

internal class CardPhotoStore(private val directory: File, private val stored: File) {
    fun file(id: String): File? = runCatching { UUID.fromString(id) }.getOrNull()
        ?.let { File(stored, "$it.png").takeIf(File::isFile) ?: File(directory, "$it.png").takeIf(File::isFile) }

    fun keep(bitmap: Bitmap): String {
        directory.mkdirs()

        val id = UUID.randomUUID().toString()
        val file = File(directory, "$id.png")

        try {
            file.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) throw IOException("Photo copy failed")
            }
        } catch (failure: IOException) {
            file.delete()

            throw failure
        }

        return id
    }

    fun preserve(ids: Set<String>) {
        stored.mkdirs()

        for (id in ids) {
            val source = file(id)?.takeUnless { it.parentFile == stored } ?: continue

            val temp = File.createTempFile("photo-", ".tmp", stored)

            try {
                source.copyTo(temp, overwrite = true)
                Files.move(temp.toPath(), File(stored, source.name).toPath(), StandardCopyOption.ATOMIC_MOVE)
            } finally {
                temp.delete()
            }
        }
    }

    fun pruneStored(ids: Set<String>) {
        stored.listFiles().orEmpty().filter { it.extension == "png" &&
            it.nameWithoutExtension !in ids }.forEach { old ->
            directory.mkdirs()
            old.renameTo(File(directory, old.name))
        }
    }

    fun pruneCache() {
        directory.mkdirs()

        val expired = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)
        directory.listFiles().orEmpty().filter { it.lastModified() < expired }.forEach { it.delete() }
    }
}
