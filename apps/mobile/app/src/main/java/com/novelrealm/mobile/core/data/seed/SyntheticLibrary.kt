package com.novelrealm.mobile.core.data.seed

import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListChange
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.data.sourcedb.SourceRepository
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8

/** The source every made-up novel belongs to: a stub, with no site behind it, so nothing it holds reaches a site. */
internal const val SEED_SOURCE = "seed"
internal const val SEED_CATEGORIES = 5
private const val READ_STEP = 37

/** The size of the library to make up. */
data class SeedSize(val novels: Int, val chapters: Int)

/** The repositories of the open profile that hold the novels of the made-up library and their shelves. */
class SeedShelves(
    val sources: SourceRepository,
    val categories: CategoryRepository,
    val novels: NovelRepository,
    val novelCategories: NovelCategoryRepository,
)

/** The repositories of the open profile that hold the chapters of the made-up library and what was read of them. */
class SeedReading(
    val chapterLists: ChapterListRepository,
    val chapters: ChapterRepository,
    val history: HistoryRepository,
)

/** Where the made-up library is written: the repositories of the open profile, and the folder of the downloads. */
class SeedStores(val shelves: SeedShelves, val reading: SeedReading, val downloads: File)

/**
 * A large library made up on the device, for the benchmarks, the baseline profile and the phone checks: novels of a
 * stub source in five categories, part of each read with its history, every write going through the repositories.
 * Each novel also gets the downloaded text of its last chapter read and of the next one, which the reader, History
 * and the novel's Continue open without a site. A library already made up is left as it is.
 */
class SyntheticLibrary(
    private val stores: SeedStores,
    private val log: (String) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Instant = Clock.System::now,
) {

    /** Makes up the library of [size], and says how many novels it wrote: none when it was made up before. */
    suspend fun run(size: SeedSize): Int {
        val started = TimeSource.Monotonic.markNow()
        val sourceId = stores.shelves.sources.ensureSource(SEED_SOURCE)

        // The last novel is written last: a seed that failed before it is not taken for a library made up.
        if (stores.shelves.novels.getNovelByUrlAndSourceId(novelUrl(size.novels - 1), sourceId) != null) {
            log("The library was made up already")

            return 0
        }

        val categories = categoryIds()
        val at = now()

        repeat(size.novels) { index ->
            val novelId = storeNovel(sourceId, index, at)

            storeChapters(novelId, index, size.chapters, at)
            stores.shelves.novelCategories.setNovelCategories(novelId, listOf(categories[index % categories.size]))
        }

        log("Generated ${size.novels} novels of ${size.chapters} chapters in ${started.elapsedNow().inWholeSeconds} s")

        return size.novels
    }

    private suspend fun categoryIds(): List<Long> {
        val names = (1..SEED_CATEGORIES).map { "Seed $it" }
        val existing = stores.shelves.categories.getAll().map { it.name }.toSet()

        stores.shelves.categories.insertAll(names.withIndex().filterNot { it.value in existing }
            .map { (index, name) -> NewCategory(name, 0, seedCategoryUuid(index + 1)) })

        return stores.shelves.categories.getAll().filter { it.name in names }.map { it.id }
    }

    private suspend fun storeNovel(sourceId: Long, index: Int, at: Instant): Long {
        val novel = stores.shelves.novels
            .insertNetworkNovel(listOf(novelOf(sourceId, novelUrl(index), "Seed novel $index")))
            .single()

        stores.shelves.novels.update(NovelUpdate(novel.id) { favoriteAt = at - 30.days + index.minutes })

        return novel.id
    }

    private suspend fun storeChapters(novelId: Long, index: Int, count: Int, at: Instant) {
        val added = stores.reading.chapterLists.updateFromRemote(ChapterListChange(added = (1..count).map { number ->
            chapterOf(novelId, "${novelUrl(index)}/$number", number, at - (count - number).minutes)
                .copy(sourceOrder = (count - number).toLong())
        }))

        val read = added.take(index * READ_STEP % count)

        stores.reading.chapters.setRead(read.map { it.id }, read = true)
        read.lastOrNull()?.let { stores.reading.history.upsertHistory(HistoryUpdate(it.id, at - index.minutes, 0)) }
        listOfNotNull(read.lastOrNull(), added.getOrNull(read.size)).forEach { writeText(novelUrl(index), it) }
    }

    /** Writes the text of [chapter] where the downloader would: `<family>/<sha1 of the novel>/<sha1 of it>.txt`. */
    private suspend fun writeText(novelUrl: String, chapter: Chapter) = withContext(io) {
        val folder = File(File(stores.downloads, SEED_SOURCE), novelUrl.hashed())

        folder.mkdirs()
        File(folder, chapter.url.hashed() + TEXT_SUFFIX).writeText(chapterText(chapter.chapterNumber.toInt()))
    }
}

private const val TEXT_SUFFIX = ".txt"
private const val SEED_CATEGORY_UUID_PREFIX = "00000000-5eed-4000-8000-"
private const val SEED_CATEGORY_UUID_TAIL = 12

private fun novelUrl(index: Int) = "/seed/$index"

/** The uuid of the seed's shelf [number], whose prefix keeps it out of the sync's push (sync_collect.sq). */
internal fun seedCategoryUuid(number: Int) =
    SEED_CATEGORY_UUID_PREFIX + number.toString().padStart(SEED_CATEGORY_UUID_TAIL, '0')

private fun String.hashed(): String = encodeUtf8().sha1().hex()
