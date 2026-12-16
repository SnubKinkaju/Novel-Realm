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
// Modified for Novel Realm: the texts of chapters in place of the images, keyed by the family of the novel's site and
// the chapter's address rather than by the novel's id, which belongs to one profile, and the folders given rather than
// read from a Context.
package com.novelrealm.mobile.core.data.chaptercache

import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

private val cacheJson = Json { ignoreUnknownKeys = true }

/** Where the entries of the cache go, [entries], which the system may clear, and their indexes, [indexes]. */
data class CacheFolders(val entries: File, val indexes: File)

/** A chapter of a site: the family of the site, which its language variants share, and its address there. */
data class CachedChapter(val familyKey: String, val url: String)

/** A text as the cache keeps it, with the address it is of: an entry of another chapter reads as absent. */
@Serializable
private data class CachedText(val familyKey: String, val url: String, val text: String)

/**
 * The texts of the chapters read online.
 *
 * A text lasts a day, as Mihon keeps the images of a chapter, so that opening a chapter again does not ask its site
 * again.
 *
 * A text is keyed by its chapter's address on the site of its family, as Mihon keys a page list by its chapter: every
 * profile of the phone finds it, whatever local id the chapter has there.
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

    suspend fun getText(chapter: CachedChapter): String? =
        texts.read(textKey(chapter), serializer<CachedText>())?.takeIf { it.matches(chapter) }?.text

    suspend fun putText(chapter: CachedChapter, text: String) =
        texts.write(textKey(chapter), serializer<CachedText>(), CachedText(chapter.familyKey, chapter.url, text))

    /**
     * Keeps [text] in the background, as Mihon writes the pages it read once they show: the reader does not wait for
     * the text to be encoded and written.
     */
    fun keepText(chapter: CachedChapter, text: String) {
        scope.launch(dispatcher) { putText(chapter, text) }
    }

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

    private fun textKey(chapter: CachedChapter) = "chapter/${chapter.familyKey}/${chapter.url}"
}

private fun CachedText.matches(chapter: CachedChapter) = familyKey == chapter.familyKey && url == chapter.url
