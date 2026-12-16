// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the directory classes, the folder scan of renewCache and the disk index of
// app/src/main/java/eu/kanade/tachiyomi/data/download/DownloadCache.kt.
// Modified for Novel Realm: plain files under the app's own folder instead of UniFile; a source folder is named by its
// family key, from which the source id derives, so the scan waits for no source to load; a chapter is a .txt file,
// and a write in progress (.tmp) is left out as Mihon leaves out its _tmp folders.
package com.novelrealm.mobile.core.data.download.files

import java.io.File
import java.io.IOException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf

/** The folders under the root of the downloads, by the family key that names each. */
@Serializable
class RootDirectory(val sourceDirs: Map<String, SourceDirectory> = emptyMap())

/** The novel folders of a source, by name. */
@Serializable
class SourceDirectory(val novelDirs: Map<String, NovelDirectory> = emptyMap())

/** The chapter files of a novel, by name; replaced rather than changed, so a lookup always reads a whole set. */
@Serializable
class NovelDirectory(val chapterFiles: Set<String> = emptySet())

/** Lists the folders under [root], the only place a scan reads the disk. */
fun scanDownloads(root: File): RootDirectory {
    val sourceDirs = root.subDirs().associate { sourceDir ->
        val novelDirs = sourceDir.subDirs().associate { novelDir ->
            val chapters = novelDir.listFiles().orEmpty()
                .filter { it.isFile && it.name.endsWith(DownloadProvider.CHAPTER_SUFFIX) }
                .mapTo(HashSet()) { it.name }

            novelDir.name to NovelDirectory(chapters)
        }

        sourceDir.name to SourceDirectory(novelDirs)
    }

    return RootDirectory(sourceDirs)
}

private fun File.subDirs(): List<File> = listFiles().orEmpty().filter { it.isDirectory && it.name.isNotBlank() }

/** The index Mihon keeps on disk, so that a start knows the downloads before its first scan ends. */
@OptIn(ExperimentalSerializationApi::class)
class DownloadDiskIndex(private val file: File) {

    fun read(): RootDirectory? = try {
        if (file.isFile) ProtoBuf.decodeFromByteArray<RootDirectory>(file.readBytes()) else null
    } catch (_: SerializationException) {
        file.delete()
        null
    } catch (_: IOException) {
        null
    }

    /** Written beside the file, then renamed over it, so that a crash leaves the old index or none. */
    fun write(root: RootDirectory) {
        val bytes = ProtoBuf.encodeToByteArray(root)
        val partial = File(file.path + DownloadProvider.TMP_SUFFIX)

        try {
            file.parentFile?.mkdirs()
            partial.writeBytes(bytes)

            if (!partial.renameTo(file)) partial.delete()
        } catch (_: IOException) {
            partial.delete()
        }
    }

    fun delete() {
        file.delete()
    }
}
