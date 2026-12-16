// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/DownloadProvider.kt.
// Modified for Novel Realm: the folders are named by natural keys rather than display names, so that a rename, a
// reinstall, a restore or another profile finds the files again: <family key>/<sha1 of the novel's address>/<sha1 of
// the chapter's address>.txt under the app's own files, which every profile shares; a chapter is one text file, so
// there are no legacy names, no CBZ and no storage location to pick.
package com.novelrealm.mobile.core.data.download.files

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel
import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8

/** The key of the site family of a source, which names its folder: `royalroad`, `archiveofourown`. */
fun interface SourceKeys {
    suspend fun keyOf(sourceId: Long): String?
}

/**
 * Where the downloads are saved: /<root>/<family key>/<novel>/<chapter>.txt, the novel and the chapter named by the
 * sha1 of their address on the site.
 */
class DownloadProvider(
    val root: File,
    private val sourceKeys: SourceKeys,
    private val io: CoroutineContext,
) {

    /** The folder of [novel], created when missing. */
    suspend fun getNovelDir(novel: Novel): Result<File> = withContext(io) {
        val key = sourceKeys.keyOf(novel.source)
            ?: return@withContext Result.failure(IOException("No site for the source ${novel.source}"))
        val dir = File(File(root, key), getNovelDirName(novel.url))

        if (dir.isDirectory || dir.mkdirs()) Result.success(dir) else Result.failure(IOException("Cannot create $dir"))
    }

    /** The folder of [novel] if it exists. */
    suspend fun findNovelDir(novel: Novel): File? = findNovelDir(novel.source, novel.url)

    /** The folder of the novel at [novelUrl] on [sourceId] if it exists, for a novel known by its keys only. */
    suspend fun findNovelDir(sourceId: Long, novelUrl: String): File? = withContext(io) {
        val key = sourceKeys.keyOf(sourceId)

        key?.let { File(File(root, it), getNovelDirName(novelUrl)) }?.takeIf(File::isDirectory)
    }

    /** The file of [chapter] if it exists. This reads the disk: a row asks [DownloadCache] instead. */
    suspend fun findChapterFile(novel: Novel, chapter: Chapter): File? =
        findNovelDir(novel)?.let { File(it, getChapterFileName(chapter.url)) }?.takeIf(File::isFile)

    /** The files of the [chapters] of [novel] that exist, by chapter id. */
    suspend fun findChapterFiles(novel: Novel, chapters: List<Chapter>): Map<Long, File> {
        val dir = findNovelDir(novel) ?: return emptyMap()

        return withContext(io) {
            chapters.mapNotNull { chapter ->
                File(dir, getChapterFileName(chapter.url)).takeIf(File::isFile)?.let { chapter.id to it }
            }.toMap()
        }
    }

    companion object {
        const val CHAPTER_SUFFIX = ".txt"

        /** What a write in progress is named until its text is whole, as Mihon's `_tmp` folders. */
        const val TMP_SUFFIX = ".tmp"

        fun getNovelDirName(novelUrl: String): String = novelUrl.encodeUtf8().sha1().hex()

        fun getChapterFileName(chapterUrl: String): String = chapterUrl.encodeUtf8().sha1().hex() + CHAPTER_SUFFIX
    }
}
