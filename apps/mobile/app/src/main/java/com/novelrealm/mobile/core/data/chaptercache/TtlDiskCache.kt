// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/mihon/core/common/cache/TtlDiskCache.kt.
// Modified for Novel Realm: the index read and written by TtlDiskIndex, the clock and the delay of a save in
// CacheClock, and without the sizes, open and contains, which the chapter cache does not use.
package com.novelrealm.mobile.core.data.chaptercache

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8

/** The time a [TtlDiskCache] dates its entries with, and how long after a change it saves its index. */
data class CacheClock(val now: () -> Long = System::currentTimeMillis, val saveDelay: Duration = 2.seconds)

/**
 * A disk cache whose entries expire [ttl] after they are written, which is all that bounds its size.
 *
 * An entry is one file named after the hash of its key. It is written to a temporary file and moved into place, so a
 * crash or a failed write leaves either the old entry or none, never a partial one.
 *
 * The index records when each entry was written. It is kept apart from the entries, in [indexFile], so that clearing
 * them, as the system does with cache directories, leaves it in place, and it is saved in [scope] a while after a
 * change, so that a burst of writes saves it once. Loading reconciles it with the files there are, so that an index
 * lost or out of date only costs the write times it missed, which then come from the modification times of the files.
 */
class TtlDiskCache(
    val directory: File,
    indexFile: File,
    private val ttl: Duration,
    scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: CacheClock = CacheClock(),
) {

    private val index = TtlDiskIndex(indexFile)
    private val mutex = Mutex()

    // In the order they were written, so that the expired ones come first.
    private val entries = LinkedHashMap<String, CacheEntry>()
    private var loaded = false
    private var latestWrite = 0L
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch(dispatcher) {
            saveRequests.consumeEach {
                delay(clock.saveDelay)
                mutex.withLock { index.save(entries.values) }
            }
        }
    }

    /** The file holding the value of [key], or null when there is none, it expired or it was deleted. */
    suspend fun get(key: String): File? = locked {
        val entry = entries[fileName(key)]

        if (entry != null && (entry.isExpired() || !entry.file.exists())) remove(entry)

        entry?.takeIf { it.file.exists() }?.file
    }

    /** Stores what [write] writes as the value of [key], replacing any there is; nothing is stored when it throws. */
    @Throws(IOException::class)
    suspend fun put(key: String, write: (OutputStream) -> Unit): File = withContext(dispatcher) {
        // Before the temporary file exists, as loading deletes those left over.
        mutex.withLock { load() }

        val name = fileName(key)
        val temp = tempFile(directory, name)

        try {
            openFresh(directory, temp).use(write)
            mutex.withLock { adopt(temp, name) }
        } finally {
            temp.delete()
        }
    }

    suspend fun remove(key: String): Boolean = locked {
        val entry = entries[fileName(key)]

        entry?.let(::remove)
        entry != null
    }

    /** Runs [block] on the [dispatcher] holding the lock, once the entries are loaded. */
    private suspend inline fun <T> locked(crossinline block: () -> T): T = withContext(dispatcher) {
        mutex.withLock {
            load()
            settleClock()
            block()
        }
    }

    private fun adopt(temp: File, name: String): File {
        val file = File(directory, name)
        val entry = CacheEntry(file, clock.now())

        moveAtomically(temp, file)
        entries.remove(name)
        entries[name] = entry
        latestWrite = maxOf(latestWrite, entry.writtenAt)
        removeExpired()
        changed()

        return file
    }

    private fun load() {
        if (loaded) return

        loaded = true
        index.deleteLeftovers()

        val indexed = index.read()
        val found = directory.listFiles().orEmpty().mapNotNull { file -> entryOf(file, indexed) }

        found.sortedBy { it.writtenAt }.forEach { entry ->
            entries[entry.file.name] = entry
            latestWrite = maxOf(latestWrite, entry.writtenAt)
        }

        if (found.size != indexed.size || found.any { it.file.name !in indexed }) changed()

        removeExpired()
    }

    /**
     * Treats the entries written after the current time, which a clock set back leaves, as written now: they then
     * expire [ttl] from now rather than after the skew too, and stay in the order of their writes for [removeExpired].
     */
    private fun settleClock() {
        val time = clock.now()

        if (time >= latestWrite) return

        entries.replaceAll { _, entry -> if (entry.writtenAt > time) CacheEntry(entry.file, time) else entry }
        latestWrite = time
        changed()
    }

    private fun removeExpired() {
        settleClock()

        val expired = entries.values.takeWhile { it.isExpired() }

        expired.forEach { entry ->
            entries.remove(entry.file.name)
            entry.file.delete()
        }

        if (expired.isNotEmpty()) changed()
    }

    private fun remove(entry: CacheEntry) {
        entries.remove(entry.file.name)
        entry.file.delete()
        changed()
    }

    private fun changed() {
        if (clock.saveDelay <= Duration.ZERO) index.save(entries.values) else saveRequests.trySend(Unit)
    }

    private fun CacheEntry.isExpired() = clock.now() - writtenAt >= ttl.inWholeMilliseconds
}

private fun fileName(key: String) = key.encodeUtf8().sha256().hex()

private fun openFresh(directory: File, temp: File): OutputStream = try {
    directory.mkdirs()
    temp.outputStream()
} catch (_: FileNotFoundException) {
    // The system deleted the directory in between.
    directory.mkdirs()
    temp.outputStream()
}

/** A temporary file was left by a write that never finished; a file the index lacks was written after its save. */
private fun entryOf(file: File, indexed: Map<String, Long>): CacheEntry? {
    if (TEMP_INFIX in file.name) {
        file.delete()

        return null
    }

    return CacheEntry(file, indexed[file.name] ?: file.lastModified())
}
