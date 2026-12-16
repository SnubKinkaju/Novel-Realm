// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/DownloadPendingDeleter.kt.
// Modified for Novel Realm: the downloads are shared by every profile, so an entry names its novel and chapters by the
// keys their files are named after (the source and the addresses) rather than by the ids of one profile's database;
// the entries are one JSON file instead of a preference file.
package com.novelrealm.mobile.core.data.download.manager

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel
import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The chapters at [chapterUrls] of the novel at [novelUrl] on [sourceId], whose files are to be deleted. */
@Serializable
data class PendingDeletion(val sourceId: Long, val novelUrl: String, val chapterUrls: List<String>)

/** Keeps the chapters to delete later, when the reader closes, in [file]: a restart in between keeps them. */
class DownloadPendingDeleter(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true }

    /** Adds [chapters] of [novel] to the chapters to delete; a chapter added already is not added twice. */
    @Synchronized
    fun addChapters(chapters: List<Chapter>, novel: Novel) {
        if (chapters.isEmpty()) return

        val entries = decodeAll().toMutableList()
        val index = entries.indexOfFirst { it.sourceId == novel.source && it.novelUrl == novel.url }
        val saved = entries.getOrNull(index)?.chapterUrls.orEmpty()
        val urls = (saved + chapters.map(Chapter::url)).distinct()

        if (urls.size == saved.size) return

        val entry = PendingDeletion(novel.source, novel.url, urls)

        if (index >= 0) entries[index] = entry else entries += entry
        write(entries)
    }

    /** The chapters to delete, by novel; they are forgotten here, the caller deleting them. */
    @Synchronized
    fun getPendingChapters(): List<PendingDeletion> {
        val entries = decodeAll()

        file.delete()

        return entries
    }

    private fun decodeAll(): List<PendingDeletion> = try {
        if (file.isFile) json.decodeFromString<List<PendingDeletion>>(file.readText()) else emptyList()
    } catch (_: SerializationException) {
        emptyList()
    } catch (_: IOException) {
        emptyList()
    }

    private fun write(entries: List<PendingDeletion>) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(entries))
    }
}
