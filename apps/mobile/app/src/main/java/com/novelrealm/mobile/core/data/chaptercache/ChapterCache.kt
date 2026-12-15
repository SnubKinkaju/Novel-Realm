// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/data/cache/ChapterCache.kt.
// Modified for Novel Realm: the texts of chapters in place of the images, keyed by the server's id of the chapter, the
// chapter lists of the sites in place of the page lists, keyed by the edition, and the folders given rather than read
// from a Context.
package com.novelrealm.mobile.core.data.chaptercache

import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.source.novel.EMPTY_MEMO
import com.novelrealm.mobile.core.data.source.novel.SChapter
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val cacheJson = Json { ignoreUnknownKeys = true }

/** Where the entries of the cache go, [entries], which the system may clear, and their indexes, [indexes]. */
data class CacheFolders(val entries: File, val indexes: File)

/**
 * The texts of the chapters read online, and the chapter lists of the sites they were found in.
 *
 * A text lasts a day, as Mihon keeps the images of a chapter, so that opening a chapter again does not ask its site
 * again. A chapter list lasts a day too, where Mihon keeps a page list an hour: the address of a chapter does not
 * rotate as the address of an image does, and a chapter the list lacks has the list read again.
 *
 * A text is keyed by the server's id of its chapter alone, as Mihon keys a page list by its chapter: the reader finds a
 * text kept here before it knows the edition of the chapter, which only the list of the novel says.
 */
class ChapterCache(
    folders: CacheFolders,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    clock: CacheClock = CacheClock(),
) {

    private val texts = TtlDiskCache(
        File(folders.entries, "texts"), File(folders.indexes, "texts.index"), 1.days, scope, dispatcher, clock,
    )

    private val chapterLists = TtlDiskCache(
        File(folders.entries, "chapters"), File(folders.indexes, "chapters.index"), 1.days, scope, dispatcher, clock,
    )

    suspend fun getText(chapterId: Long): ChapterText? = texts.read(textKey(chapterId), ChapterText.serializer())

    suspend fun putText(text: ChapterText) = texts.write(textKey(text.id), ChapterText.serializer(), text)

    /**
     * Keeps [text] in the background, as Mihon writes the pages it read once they show: the reader does not wait for
     * the text to be encoded and written.
     */
    fun keepText(text: ChapterText) {
        scope.launch(dispatcher) { putText(text) }
    }

    suspend fun getChapterList(editionId: Long): List<SChapter>? =
        chapterLists.read(editionId.toString(), listSerializer)?.map(CachedChapter::toSChapter)

    suspend fun putChapterList(editionId: Long, chapters: List<SChapter>) =
        chapterLists.write(editionId.toString(), listSerializer, chapters.map(::CachedChapter))

    private suspend fun <T> TtlDiskCache.read(key: String, serializer: KSerializer<T>): T? {
        val file = get(key) ?: return null

        return try {
            withContext(dispatcher) { cacheJson.decodeFromString(serializer, file.readText()) }
        } catch (_: IOException) {
            // Deleted since it was looked up.
            null
        } catch (_: SerializationException) {
            remove(key)
            null
        }
    }

    private suspend fun <T> TtlDiskCache.write(key: String, serializer: KSerializer<T>, value: T) {
        val bytes = withContext(dispatcher) { cacheJson.encodeToString(serializer, value).encodeToByteArray() }

        try {
            put(key) { it.write(bytes) }
        } catch (_: IOException) {
            // The entry stays as it was, and the next read asks the site again.
        }
    }

    private fun textKey(chapterId: Long) = "chapter/$chapterId"

    private companion object {
        val listSerializer: KSerializer<List<CachedChapter>> = ListSerializer(CachedChapter.serializer())
    }
}

/** A chapter of a site's list as the cache keeps it. */
@Serializable
private data class CachedChapter(
    val url: String,
    val name: String,
    val chapterNumber: Float,
    val dateUpload: Long = 0,
    val memo: JsonObject = EMPTY_MEMO,
) {
    constructor(chapter: SChapter) : this(chapter.url, chapter.name, chapter.chapterNumber, chapter.dateUpload,
        chapter.memo)

    fun toSChapter() = SChapter(url, name, chapterNumber, dateUpload = dateUpload, memo = memo)
}
