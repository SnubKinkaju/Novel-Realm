package com.novelrealm.mobile.core.data.library.display

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val SHELVES = "shelves.json"
private const val TAB = "tab-"
private const val JSON = ".json"

/** The first page a tab last showed, with the criteria that page answers. */
@Serializable
data class LibraryTabSnapshot(val criteria: LibraryCriteria, val page: LibraryBrowseResponse)

/** The shelves the library last showed, and the first page of each tab it showed, by tab key. */
data class LibrarySnapshot(val summary: ShelfSummaryResponse, val tabs: Map<String, LibraryTabSnapshot>)

/**
 * Keeps the library of each reader on the device, a folder per account and a file per tab, so that a cold start draws
 * every tab seen online before the network answers, offline too, as Mihon draws its library from its database. Another
 * reader never reads it, and a session that predates the user id keeps nothing. Decoding loads the serializers of every
 * model of a page, which would hold the first frame on the main thread: every access runs on [dispatcher].
 */
class LibrarySnapshotStore(
    private val root: () -> File?,
    private val account: () -> Long?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val warm = AtomicReference<Deferred<Pair<Long, LibrarySnapshot?>?>?>(null)
    private val writing = Mutex()

    /** Starts reading the library of the signed-in reader, so that it is ready when the library opens. */
    fun preload(scope: CoroutineScope) {
        warm.set(scope.async(dispatcher) { account()?.let { it to load(it) } })
    }

    /** The reader signed in now, whose library a screen opened now reads and writes until it closes. */
    val currentOwner: Long? get() = account()

    // The preloaded library serves one read: a library opened later may have written since.
    suspend fun read(owner: Long?): LibrarySnapshot? {
        val preloaded = warm.getAndSet(null)?.await()

        return when {
            owner == null -> null
            preloaded?.first == owner -> preloaded.second
            else -> withContext(dispatcher) { load(owner) }
        }
    }

    /** Keeps [summary], and forgets the tabs whose key is not in [tabs]: their shelf was deleted. */
    suspend fun writeShelves(owner: Long?, summary: ShelfSummaryResponse, tabs: Set<String>) = inFolder(owner) {
        save(it, SHELVES, json.encodeToString(ShelfSummaryResponse.serializer(), summary))
        forget(it) { key -> key !in tabs }
    }

    suspend fun writeTab(owner: Long?, key: String, tab: LibraryTabSnapshot) = inFolder(owner) {
        save(it, "$TAB$key$JSON", json.encodeToString(LibraryTabSnapshot.serializer(), tab))
    }

    /** Forgets the tabs of [keys], which the library stopped trusting after a change to the shelves. */
    suspend fun forgetTabs(owner: Long?, keys: Set<String>) {
        if (keys.isNotEmpty()) inFolder(owner) { forget(it) { key -> key in keys } }
    }

    // An unreadable shelf or tab, of an older format, is dropped: the network answers a moment later anyway.
    private fun load(owner: Long): LibrarySnapshot? {
        val folder = folderOf(owner)
        val summary = folder?.let { decode(File(it, SHELVES), ShelfSummaryResponse.serializer()) }

        if (folder == null || summary == null) return null

        val tabs = folder.listFiles { file -> file.name.startsWith(TAB) && file.name.endsWith(JSON) }.orEmpty()
            .mapNotNull { file -> decode(file, LibraryTabSnapshot.serializer())?.let { keyOf(file) to it } }

        return LibrarySnapshot(summary, tabs.toMap())
    }

    private fun <T> decode(file: File, serializer: KSerializer<T>): T? = try {
        file.takeIf { it.isFile }?.let { json.decodeFromString(serializer, it.readText()) }
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    /**
     * Runs [change] in the folder of [owner], under the lock, dropped once [owner] signed out. The library and its
     * shelf manager each write, through the one store of the app. The device keeps one reader's library, as it did
     * before it kept a file per tab: the folder of another account goes at the first write of the next one.
     */
    private suspend fun inFolder(owner: Long?, change: (File) -> Unit) = writing.withLock {
        withContext(dispatcher) {
            val folder = owner?.takeIf { it == account() }?.let(::folderOf) ?: return@withContext

            try {
                folder.parentFile?.listFiles { other -> other != folder }?.forEach { it.deleteRecursively() }
                folder.mkdirs()
                change(folder)
            } catch (_: IOException) {
                // A library that cannot be written only costs the next cold start its instant grid.
            }
        }
    }

    private fun folderOf(owner: Long): File? = root()?.let { File(it, owner.toString()) }
}

/** Written aside then renamed, so that a read never meets half a file. */
private fun save(folder: File, name: String, text: String) {
    val draft = File(folder, "$name.part")

    draft.writeText(text)
    draft.renameTo(File(folder, name))
}

private fun forget(folder: File, dropped: (String) -> Boolean) {
    folder.listFiles { file -> file.name.startsWith(TAB) && dropped(keyOf(file)) }.orEmpty().forEach { it.delete() }
}

private fun keyOf(file: File): String = file.name.removePrefix(TAB).removeSuffix(JSON)
