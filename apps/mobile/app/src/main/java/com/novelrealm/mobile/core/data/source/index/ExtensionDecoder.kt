package com.novelrealm.mobile.core.data.source.index

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeDefinition
import java.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Decodes the files of the extensions. A key the app does not know is skipped, and so is a value it does not know
 * where the field has a default, so that a file may grow without breaking the apps already installed; a file for a
 * newer app is refused before its body is read.
 */
object ExtensionDecoder {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun index(bytes: ByteArray): ExtensionIndex = decode(ExtensionIndex.serializer(), bytes)

    fun site(bytes: ByteArray): SiteDefinition = decode(SiteDefinition.serializer(), bytes)

    fun theme(bytes: ByteArray): ThemeDefinition = decode(ThemeDefinition.serializer(), bytes)

    private fun <T> decode(serializer: KSerializer<T>, bytes: ByteArray): T {
        val text = bytes.decodeToString()
        val header = read(FileHeader.serializer(), text)

        if (header.schema > AppEngine.FILE_SCHEMA || header.minAppEngine > AppEngine.VERSION) {
            throw ExtensionFileException.TooNew(header.schema, header.minAppEngine)
        }

        return read(serializer, text)
    }

    private fun <T> read(serializer: KSerializer<T>, text: String): T = try {
        json.decodeFromString(serializer, text)
    } catch (error: IllegalArgumentException) {
        throw ExtensionFileException.Unreadable(error)
    }
}

/** The fields every file of the extensions starts with, read before the rest. */
@Serializable
private data class FileHeader(val schema: Int, val minAppEngine: Int)

/** A file of the extensions this build cannot use. */
sealed class ExtensionFileException(message: String, cause: Throwable? = null) : IOException(message, cause) {

    class TooNew(schema: Int, minAppEngine: Int) : ExtensionFileException(
        "Written for schema $schema and engine $minAppEngine; this build reads schema ${AppEngine.FILE_SCHEMA} " +
            "and runs engine ${AppEngine.VERSION}",
    )

    class Unreadable(cause: IllegalArgumentException) : ExtensionFileException("Unreadable: ${cause.message}", cause)
}
