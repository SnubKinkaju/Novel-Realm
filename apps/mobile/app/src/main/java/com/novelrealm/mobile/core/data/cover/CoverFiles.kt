// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/coil/MangaCoverFetcher.kt (the
// reads and writes of the disk cache and of the cover cache).
// Modified for Novel Realm: apart from the fetcher, so that each stays within the size of a class; a write that fails
// is logged with android.util.Log rather than logcat.
package com.novelrealm.mobile.core.data.cover

import android.util.Log
import coil3.ImageLoader
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.request.Options
import java.io.File
import java.io.IOException
import okhttp3.Response
import okio.FileSystem
import okio.Source
import okio.buffer
import okio.sink

private const val TAG = "Covers"

/** The cover of one fetch on disk: in the image loader's cache under [diskCacheKey], or in the cover cache. */
internal class CoverFiles(
    private val imageLoader: ImageLoader,
    private val options: Options,
    private val diskCacheKey: Lazy<String>,
) {

    fun readFromDiskCache(): DiskCache.Snapshot? =
        if (options.diskCachePolicy.readEnabled) imageLoader.diskCache?.openSnapshot(diskCacheKey.value) else null

    /** Moves [snapshot] into [cacheFile] when the novel is in the library, and returns the file; null otherwise. */
    fun moveSnapshotToCoverCache(snapshot: DiskCache.Snapshot, cacheFile: File?): File? {
        if (cacheFile == null) return null

        return try {
            imageLoader.diskCache?.run {
                fileSystem.source(snapshot.data).use { input -> writeSourceToCoverCache(input, cacheFile) }
                remove(diskCacheKey.value)
            }

            cacheFile.takeIf { it.exists() }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write snapshot data to cover cache ${cacheFile.name}", e)

            null
        }
    }

    /** Writes the answer into [cacheFile] when the novel is in the library, and returns the file; null otherwise. */
    fun writeResponseToCoverCache(response: Response, cacheFile: File?): File? {
        if (cacheFile == null || !options.diskCachePolicy.writeEnabled) return null

        return try {
            response.peekBody(Long.MAX_VALUE).source().use { input -> writeSourceToCoverCache(input, cacheFile) }

            cacheFile.takeIf { it.exists() }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write response data to cover cache ${cacheFile.name}", e)

            null
        }
    }

    fun writeToDiskCache(response: Response): DiskCache.Snapshot? {
        val diskCache = imageLoader.diskCache
        val editor = diskCache?.openEditor(diskCacheKey.value) ?: return null

        try {
            diskCache.fileSystem.write(editor.data) { response.body.source().readAll(this) }

            return editor.commitAndOpenSnapshot()
        } catch (e: IOException) {
            runCatching { editor.abort() }

            throw e
        }
    }

    fun imageSource(snapshot: DiskCache.Snapshot): ImageSource = ImageSource(
        file = snapshot.data,
        fileSystem = FileSystem.SYSTEM,
        diskCacheKey = diskCacheKey.value,
        closeable = snapshot,
    )

    private fun writeSourceToCoverCache(input: Source, cacheFile: File) {
        cacheFile.parentFile?.mkdirs()
        cacheFile.delete()

        try {
            cacheFile.sink().buffer().use { output -> output.writeAll(input) }
        } catch (e: IOException) {
            cacheFile.delete()

            throw e
        }
    }
}
