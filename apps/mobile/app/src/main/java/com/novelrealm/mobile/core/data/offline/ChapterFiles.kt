package com.novelrealm.mobile.core.data.offline

import android.content.Context
import android.os.StatFs
import android.os.storage.StorageManager
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

private const val CHAPTER_SUFFIX = ".json"
private const val NOVEL_FILE = "novel.meta"
private const val LIST_FILE = "chapters.meta"
private const val PARTIAL_SUFFIX = ".part"

/**
 * The downloaded chapters in the private files of the app: a folder per novel, named after its id, holds a file per
 * chapter, `<chapterId>.json`, the chapter as the API returns it, beside the novel and the list of its downloaded
 * chapters, which the novel page reads without a network. Every call blocks: the callers run it on the IO dispatcher.
 * [DownloadedNovels] decides when they are written. [room] tells what the storage holding a file has left.
 */
open class ChapterFiles(root: File, private val json: Json, internal val room: (File) -> Long = ::freeBytes) {

    /** The folder the novels sit in, the account's own once [open] named it. */
    @Volatile var root: File = root
        private set

    /** The downloads of another folder from now on, as the shelf switches account. */
    fun open(folder: File) {
        root = folder
    }

    fun novelFolder(novelId: Long): File = File(root, novelId.toString())

    fun chapterFile(novelId: Long, chapterId: Long): File = File(novelFolder(novelId), "$chapterId$CHAPTER_SUFFIX")

    fun writeChapter(chapter: ChapterDetailResponse) {
        val text = json.encodeToString(ChapterDetailResponse.serializer(), chapter)

        write(chapterFile(chapter.novelId, chapter.id), text)
    }

    fun readChapter(novelId: Long, chapterId: Long): ChapterDetailResponse? =
        read(chapterFile(novelId, chapterId)) { json.decodeFromString(ChapterDetailResponse.serializer(), it) }

    fun writeNovel(novel: NovelDetailResponse) =
        write(File(novelFolder(novel.id), NOVEL_FILE), json.encodeToString(NovelDetailResponse.serializer(), novel))

    fun readNovel(novelId: Long): NovelDetailResponse? =
        read(File(novelFolder(novelId), NOVEL_FILE)) { json.decodeFromString(NovelDetailResponse.serializer(), it) }

    /** The list of the downloaded chapters of a novel as its file holds it, in the order of their numbers. */
    fun readList(novelId: Long): List<ChapterResponse> =
        read(File(novelFolder(novelId), LIST_FILE)) { json.decodeFromString(listSerializer, it) }.orEmpty()
            .sortedWith(chapterOrder)

    open fun writeList(novelId: Long, chapters: List<ChapterResponse>) =
        write(File(novelFolder(novelId), LIST_FILE), json.encodeToString(listSerializer, chapters))

    /** What the list says of a chapter, read from its own file. */
    fun readSummary(novelId: Long, chapterId: Long): ChapterResponse? = readChapter(novelId, chapterId)?.summary()

    /** The chapters of a novel on the device, read from the names of the files. */
    fun chapterIds(novelId: Long): Set<Long> = novelFolder(novelId).listFiles().orEmpty()
        .filter { it.name.endsWith(CHAPTER_SUFFIX) }
        .mapNotNull { it.name.removeSuffix(CHAPTER_SUFFIX).toLongOrNull() }
        .toSet()

    companion object {
        private val listSerializer = ListSerializer(ChapterResponse.serializer())

        /** The reading order of a novel's chapters, by number then by id, on the device and from the server alike. */
        val chapterOrder: Comparator<ChapterResponse> =
            compareBy<ChapterResponse> { it.chapterNumber }.thenBy { it.id }
    }
}

// The deletions and the scans of the downloads, which reach the files through the folders above.

fun ChapterFiles.deleteChapterFiles(novelId: Long, chapterIds: Collection<Long>) =
    chapterIds.forEach { chapterFile(novelId, it).delete() }

fun ChapterFiles.deleteNovel(novelId: Long) = novelFolder(novelId).deleteRecursively()

/** The partial files a write cut short by the end of the process left behind. */
fun ChapterFiles.deletePartials(novelId: Long) = novelFolder(novelId).listFiles().orEmpty()
    .filter { it.name.endsWith(PARTIAL_SUFFIX) }
    .forEach(File::delete)

fun ChapterFiles.deleteAll() {
    root.deleteRecursively()
}

/** The chapters on the device, by novel, read from the names of the files. */
fun ChapterFiles.scan(): Map<Long, Set<Long>> = root.listFiles().orEmpty()
    .mapNotNull { folder -> folder.name.toLongOrNull()?.let { it to chapterIds(it) } }
    .filter { (_, chapters) -> chapters.isNotEmpty() }
    .toMap()

/** The space of the downloads, and that of the storage holding them, which may not exist yet. */
fun ChapterFiles.space(): StorageSpace {
    val used = root.walkBottomUp().filter(File::isFile).sumOf(File::length)
    val disk = generateSequence(root) { it.parentFile }.first(File::exists)

    return StorageSpace(used, room(disk), disk.totalSpace)
}

private fun freeBytes(file: File): Long = StatFs(file.path).availableBytes

/**
 * The bytes the app may still write on the storage holding [file], the cached data of other apps the system would clear
 * for it counted in, or the free bytes when the storage manager cannot tell.
 */
fun allocatableBytes(context: Context, file: File): Long {
    val storage = context.getSystemService(StorageManager::class.java) ?: return freeBytes(file)

    return try {
        storage.getAllocatableBytes(storage.getUuidForPath(file))
    } catch (_: IOException) {
        freeBytes(file)
    }
}

/**
 * Written beside the target then renamed, so that a download cut short never leaves half a chapter. Each write has a
 * partial file of its own, so that two writes of the same target never take each other's.
 */
private fun write(file: File, text: String) {
    val folder = checkNotNull(file.parentFile)

    folder.mkdirs()

    val partial = File.createTempFile(file.name, PARTIAL_SUFFIX, folder)

    try {
        partial.writeText(text)

        if (!partial.renameTo(file)) throw IOException("Cannot write ${file.name}")
    } finally {
        partial.delete()
    }
}

private fun <T> read(file: File, decode: (String) -> T): T? {
    if (!file.isFile) return null

    return try {
        decode(file.readText())
    } catch (_: SerializationException) {
        null
    } catch (_: IOException) {
        null
    }
}

internal fun ChapterDetailResponse.summary(): ChapterResponse =
    ChapterResponse(chapterNumber = chapterNumber, createdAt = createdAt, id = id, novelId = novelId, title = title)

/** What the downloads take, [used], and what the storage holding them has left, [available], of its [total]. */
data class StorageSpace(val used: Long, val available: Long, val total: Long)
