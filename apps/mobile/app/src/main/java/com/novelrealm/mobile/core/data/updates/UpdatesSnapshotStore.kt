package com.novelrealm.mobile.core.data.updates

import com.novelrealm.client.model.UpdateEntryResponse
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** The newest updates are what a cold visit shows before the server answers; the rest can wait for it. */
internal const val KEPT_UPDATES = 200
private const val FILE_NAME = "updates.json"

/**
 * The updates as they last loaded, kept on the device in a folder per account so another account never reads them:
 * a cold visit draws them at once, as Mihon draws its updates from its database.
 */
class UpdatesSnapshotStore(private val root: File, private val account: () -> Long?, private val json: Json,
    private val dispatcher: CoroutineDispatcher) {
    private val serializer = ListSerializer(UpdateEntryResponse.serializer())

    // An unreadable or older snapshot is dropped: the server answers a moment later anyway.
    suspend fun read(): List<UpdateEntryResponse>? = withContext(dispatcher) {
        val file = account()?.let(::fileOf)?.takeIf { it.isFile } ?: return@withContext null

        try {
            json.decodeFromString(serializer, file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    /** The account signed in now, whose request the next [write] answers. */
    fun owner(): Long? = account()

    /** Kept only while [owner] is still signed in, so an answer that lands after a switch of account is dropped. */
    suspend fun write(entries: List<UpdateEntryResponse>, owner: Long?) = withContext(dispatcher) {
        val file = owner?.takeIf { it == account() }?.let(::fileOf) ?: return@withContext

        try {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(serializer, entries.take(KEPT_UPDATES)))
        } catch (_: IOException) {
            // A snapshot that cannot be written only costs the next cold visit its instant list.
        }
    }

    private fun fileOf(account: Long): File = File(File(root, account.toString()), FILE_NAME)
}
