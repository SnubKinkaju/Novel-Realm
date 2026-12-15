package com.novelrealm.mobile.core.data.offline

import android.content.Context
import android.os.StatFs
import android.os.storage.StorageManager
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.IOException

private const val CHAPTER_SUFFIX = ".json"
private const val NOVEL_FILE = "novel.meta"
private const val LIST_FILE = "chapters.meta"
private const val PARTIAL_SUFFIX = ".part"

/**
 * The downloaded chapters in the private files of the app: a folder per novel, named after its id, holds a file per
 * chapter, `<chapterId>.json`, its [ChapterText], which also reads the chapters as the API returned them that the
 * versions before wrote, beside the novel and the list of its downloaded chapters, which the novel page reads without
 * a network. Every call blocks: the callers run it on the IO dispatcher.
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

    fun writeChapter(chapter: ChapterText) {
        val text = json.encodeToString(ChapterText.serializer(), chapter)

        write(chapterFile(chapter.novelId, chapter.id), text)
    }

    fun readChapter(novelId: Long, chapterId: Long): ChapterText? =
        read(chapterFile(novelId, chapterId)) { json.decodeFromString(ChapterText.serializer(), it) }

    fun writeNovel(novel: NovelDetailResponse) =
        write(File(novelFolder(novel.id), NOVEL_FILE), json.encodeToString(novelSerializer, novel))

    fun readNovel(novelId: Long): NovelDetailResponse? =
        read(File(novelFolder(novelId), NOVEL_FILE)) { json.decodeFromString(novelSerializer, it) }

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
        // The versions of the app from before the editions wrote files without their fields: these read as the
        // novel's first edition, with no edition listed in a novel and no address for a chapter.
        private val novelSerializer = AbsentFields(NovelDetailResponse.serializer()) {
            mapOf("editions" to JsonArray(emptyList()))
        }

        private val listSerializer = ListSerializer(
            AbsentFields(ChapterResponse.serializer()) { chapter ->
                val novelId = (chapter["novelId"] as? JsonPrimitive)?.longOrNull

                mapOf("editionId" to JsonPrimitive(novelId?.let(::legacyEditionId)), "address" to JsonNull)
            },
        )

        /** The reading order of a novel's chapters, by number then by id, on the device and from the server alike. */
        val chapterOrder: Comparator<ChapterResponse> =
            compareBy<ChapterResponse> { it.chapterNumber }.thenBy { it.id }

        /**
         * The edition of a chapter whose description names none, such as a chapter downloaded by a version before the
         * editions or an update: the first edition of its novel, which took the novel's id when the novels became
         * works with editions. A chapter downloaded since names its own.
         */
        fun legacyEditionId(novelId: Long): Long = novelId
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

/** Reads an object with the [defaults] of the fields it lacks; the fields it holds keep their value. */
private class AbsentFields<T>(
    serializer: KSerializer<T>,
    private val defaults: (JsonObject) -> Map<String, JsonElement>,
) : JsonTransformingSerializer<T>(serializer) {

    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonObject) JsonObject(defaults(element) + element) else element
}

internal fun ChapterText.summary(): ChapterResponse = ChapterResponse(
    address = address,
    chapterNumber = chapterNumber,
    createdAt = createdAt,
    editionId = editionId ?: ChapterFiles.legacyEditionId(novelId),
    id = id,
    novelId = novelId,
    publishedAt = null,
    title = title,
)

/** What the downloads take, [used], and what the storage holding them has left, [available], of its [total]. */
data class StorageSpace(val used: Long, val available: Long, val total: Long)
