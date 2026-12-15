// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/mihon/core/common/cache/TtlDiskCache.kt (its
// index: readIndex, save, move and tempFile).
// Modified for Novel Realm: a class of its own, and lines of a name and a time, without the size of the entry.
package com.novelrealm.mobile.core.data.chaptercache

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

private const val HEADER = "novelrealm.TtlDiskCache 1"
internal const val TEMP_INFIX = "tmp-"

/** An entry of a [TtlDiskCache]: its file, and when it was written, in epoch milliseconds. */
internal class CacheEntry(val file: File, val writtenAt: Long)

/**
 * The index of a [TtlDiskCache], [file]: a header, then one line per entry, its file name and the time it was written.
 * It is written beside itself then moved into place, so that a save cut short leaves the index before it.
 */
internal class TtlDiskIndex(private val file: File) {

    /** The temporary files of a save that never finished. */
    fun deleteLeftovers() {
        file.parentFile?.listFiles { candidate -> candidate.name.startsWith("${file.name}.$TEMP_INFIX") }
            ?.forEach(File::delete)
    }

    /** The write time of each entry, by file name; the lines it cannot read are skipped. */
    fun read(): Map<String, Long> = try {
        file.useLines { lines ->
            val iterator = lines.iterator()

            if (!iterator.hasNext() || iterator.next() != HEADER) emptyMap()
            else iterator.asSequence().mapNotNull(::parse).toMap()
        }
    } catch (_: IOException) {
        // No index yet, or one that cannot be read: the modification times of the files stand in.
        emptyMap()
    }

    /** Writes the index as [entries] are now. */
    fun save(entries: Collection<CacheEntry>) {
        val parent = file.parentFile ?: return
        val temp = tempFile(parent, file.name)

        try {
            parent.mkdirs()
            temp.bufferedWriter().use { writer ->
                writer.write("$HEADER\n")
                entries.forEach { writer.write("${it.file.name} ${it.writtenAt}\n") }
            }

            moveAtomically(temp, file)
        } catch (_: IOException) {
            // The old index stays, and the next load reconciles it with the files.
        } finally {
            temp.delete()
        }
    }

    private fun parse(line: String): Pair<String, Long>? {
        val parts = line.split(' ')

        return parts.takeIf { it.size == 2 }?.let { (name, time) -> time.toLongOrNull()?.let { name to it } }
    }
}

internal fun tempFile(parent: File, name: String) = File(parent, "$name.$TEMP_INFIX${UUID.randomUUID()}")

internal fun moveAtomically(from: File, to: File) {
    Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}
