// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the space check of downloadChapter in
// app/src/main/java/eu/kanade/tachiyomi/data/download/Downloader.kt (MIN_DISK_SPACE) and the measures of
// app/src/main/java/eu/kanade/tachiyomi/util/storage/DiskUtil.kt.
// Modified for Novel Realm: the space the app may still allocate, the cached data of other apps the system would clear
// counted in, as the storage manager tells it.
package com.novelrealm.mobile.core.data.download.files

import android.content.Context
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File
import java.io.IOException

/** What the downloads take, [used], and what the storage holding them has left, [available], of its [total]. */
data class StorageSpace(val used: Long, val available: Long, val total: Long)

/** How much a storage holds and lets the app write, which only the system can tell. */
interface StorageMeter {
    fun availableBytes(file: File): Long

    fun totalBytes(file: File): Long
}

/** Mihon's check before a chapter downloads: at least 200 MB left on the storage of its folder. */
class DownloadSpaceCheck(private val meter: StorageMeter) {

    fun hasRoom(dir: File): Boolean = meter.availableBytes(existing(dir)) >= MIN_DISK_SPACE

    /** The bytes under [root], and the space of the storage holding it. */
    fun measure(root: File): StorageSpace {
        val used = root.walkBottomUp().filter(File::isFile).sumOf(File::length)
        val disk = existing(root)

        return StorageSpace(used, meter.availableBytes(disk), meter.totalBytes(disk))
    }

    // A folder not made yet sits on the storage of its first parent that exists.
    private fun existing(file: File): File = generateSequence(file) { it.parentFile }.firstOrNull(File::exists) ?: file

    companion object {
        const val MIN_DISK_SPACE = 200L * 1024 * 1024
    }
}

/** The storage of the device, as the system measures it. */
class AndroidStorageMeter(context: Context) : StorageMeter {

    private val storage = context.applicationContext.getSystemService(StorageManager::class.java)

    override fun availableBytes(file: File): Long {
        val manager = storage ?: return StatFs(file.path).availableBytes

        return try {
            manager.getAllocatableBytes(manager.getUuidForPath(file))
        } catch (_: IOException) {
            StatFs(file.path).availableBytes
        }
    }

    override fun totalBytes(file: File): Long = StatFs(file.path).totalBytes
}
