package com.novelrealm.mobile.core.data.history

import com.novelrealm.client.model.HistoryEntryResponse
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val FIRST_PAGE = "first-page.json"

/** How long a loaded history is shown again, on a return to its page, without asking the server. */
const val HISTORY_FRESH_MILLIS = 60_000L

/**
 * What the history keeps between visits: its first page as it last loaded, so that a visit draws it before the
 * network answers, as Mihon draws its history from its database, and when it last loaded. One folder per account, so
 * another account never reads it. A loaded history stays [fresh] for [HISTORY_FRESH_MILLIS] unless the app changed
 * the history since, which [readings] counts.
 */
class HistorySnapshotStore(
    private val root: File,
    private val account: () -> Long?,
    private val json: Json,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readings: () -> Long = { 0L },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val serializer = ListSerializer(HistoryEntryResponse.serializer())
    private val writing = Mutex()
    private var loadedAt: Long? = null
    private var readingsSeen = 0L

    val fresh: Boolean
        get() = loadedAt?.let { clock() - it < HISTORY_FRESH_MILLIS } == true && readings() == readingsSeen

    /** Taken before a load, so that a reading recorded while it runs leaves the history stale. */
    fun mark(): Long = readings()

    fun loaded(mark: Long) {
        loadedAt = clock()
        readingsSeen = mark
    }

    // A page of an older format is dropped: the network answers a moment later anyway.
    suspend fun read(): List<HistoryEntryResponse>? = withContext(dispatcher) {
        val file = page()?.takeIf { it.isFile } ?: return@withContext null

        try {
            json.decodeFromString(serializer, file.readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    /** Written aside then renamed, so that a read never meets half a page. */
    suspend fun write(entries: List<HistoryEntryResponse>) = writing.withLock {
        withContext(dispatcher) {
            val file = page() ?: return@withContext
            val draft = File(file.parentFile, "$FIRST_PAGE.part")

            try {
                file.parentFile?.mkdirs()
                draft.writeText(json.encodeToString(serializer, entries))
                draft.renameTo(file)
            } catch (_: IOException) {
                // A page that cannot be written only costs the next visit its instant list.
            }
        }
    }

    private fun page(): File? = account()?.let { File(File(root, it.toString()), FIRST_PAGE) }
}
