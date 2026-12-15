package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.chaptertext.ServerChapterText
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** The chapters around the one being read: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_CHAPTERS = 3

/** The novels whose chapter list stays in memory, for the reader to open from the page that listed them. */
private const val REMEMBERED_LISTS = 4

/**
 * What makes a chapter ready to open beyond its text: the marks under its paragraphs fetched, its words shaped with
 * the reader's type and its paragraphs hashed, off the main thread. The container gives the repository the one the app
 * runs.
 */
interface ChapterPreparation {
    suspend fun fetchMarks(chapterId: Long)

    /** Shapes the words of [content], from the paragraph at [percent] of the text, where the reader opens it. */
    fun shapeText(chapterId: Long, content: String, percent: Int)

    /** Hashes the paragraphs of [content], which the marks of the chapter and the passage it opens on land by. */
    suspend fun hashText(chapterId: Long, content: String)

    object None : ChapterPreparation {
        override suspend fun fetchMarks(chapterId: Long) = Unit

        override fun shapeText(chapterId: Long, content: String, percent: Int) = Unit

        override suspend fun hashText(chapterId: Long, content: String) = Unit
    }
}

/**
 * A downloaded chapter is read from the device first, and the list of a novel falls back to its downloads when the
 * server cannot be reached; an answer that does not decode is not offline, so it keeps its error. The text of a
 * chapter comes from [texts], which knows its edition from the list of its novel, and [siteSync] reports the chapters
 * the sites list and the server lacks, true when it took some.
 * The last lists and chapters fetched stay in memory, so that the reader neither downloads a list again nor waits for
 * a chapter fetched ahead.
 */
class ChapterRepository(
    private val chapterApi: ChapterApi,
    private val offline: OfflineShelf = OfflineShelf.Empty,
    private val preparation: ChapterPreparation = ChapterPreparation.None,
    private val texts: ChapterTextSource = ServerChapterText(chapterApi),
    private val siteSync: suspend (novelId: Long, known: List<ChapterResponse>) -> Boolean = { _, _ -> false },
) {

    private val lists = RecentEntries<Long, List<ChapterResponse>>(REMEMBERED_LISTS)
    private val chapters = RecentEntries<Long, ChapterText>(REMEMBERED_CHAPTERS)

    /** The chapters being fetched ahead, each done once its answer is in [chapters] or failed. */
    private val prefetches = mutableMapOf<Long, CompletableDeferred<Unit>>()

    /** The lists being fetched, by novel, which a second caller awaits rather than asking the server again. */
    private val listLoads = mutableMapOf<Long, CompletableDeferred<ApiResult<List<ChapterResponse>>>>()

    /**
     * The chapters of a novel in reading order, without their content: the server's list, or the downloads when it
     * cannot be reached. A list already being fetched is awaited, as the reader opens a chapter, whose text needs the
     * list, while it fetches the list.
     */
    suspend fun getChapters(novelId: Long): ApiResult<List<ChapterResponse>> {
        val mine = CompletableDeferred<ApiResult<List<ChapterResponse>>>()
        val running = synchronized(listLoads) { listLoads.putIfAbsent(novelId, mine) }

        if (running != null) return awaitList(novelId, running)

        return try {
            fetchChapters(novelId).also(mine::complete)
        } finally {
            synchronized(listLoads) { listLoads.remove(novelId, mine) }
            mine.cancel()
        }
    }

    /**
     * Mihon's pull to refresh: the chapters the sites of the novel list and the server lacks are reported first, then
     * the list is fetched again. A list never fetched in this session has nothing to compare the sites with.
     */
    suspend fun refreshChapters(novelId: Long): ApiResult<List<ChapterResponse>> {
        lists[novelId]?.let { known -> siteSync(novelId, known) }

        return getChapters(novelId)
    }

    // The fetch of another caller that was cancelled is done again for this one.
    private suspend fun awaitList(
        novelId: Long,
        running: CompletableDeferred<ApiResult<List<ChapterResponse>>>,
    ): ApiResult<List<ChapterResponse>> = try {
        running.await()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
        getChapters(novelId)
    }

    private suspend fun fetchChapters(novelId: Long): ApiResult<List<ChapterResponse>> =
        when (val result = safeApiCall { chapterApi.findAllByNovel(novelId) }) {
            is ApiResult.Success -> ApiResult.Success(result.data.sortedWith(ChapterFiles.chapterOrder))
                .also { lists.put(novelId, it.data) }
            is ApiResult.Error -> offline.chapters(novelId).takeIf { result.isConnectionFailure && it.isNotEmpty() }
                ?.let { ApiResult.Success(it) } ?: result
        }

    /** The list of the novel in reading order as it was last fetched in this session, or null when it was not. */
    fun cachedChapters(novelId: Long): List<ChapterResponse>? = lists[novelId]

    /**
     * The memory answers first: a chapter fetched ahead then opens without suspending, in the frame of the tap. A
     * chapter still being fetched ahead is awaited rather than asked for a second time.
     */
    suspend fun getChapter(novelId: Long, id: Long): ApiResult<ChapterText> {
        chapters[id]?.let { return ApiResult.Success(it) }
        synchronized(prefetches) { prefetches[id] }?.await()

        return chapters[id]?.let { ApiResult.Success(it) } ?: fetchChapter(novelId, id)
    }

    /**
     * A text the device keeps opens before the list of its novel is asked for, as Mihon reads its chapter cache first:
     * only a text to read from a site or the server needs the list, which names its edition and its address.
     */
    private suspend fun fetchChapter(novelId: Long, id: Long): ApiResult<ChapterText> {
        val kept = offline.chapter(id) ?: texts.kept(id, null)
        val result = kept?.let { ApiResult.Success(it) } ?: texts.text(id, summaryOf(novelId, id))

        if (result is ApiResult.Success) chapters.put(id, result.data)

        return result
    }

    /**
     * The text of chapter [id], [content] once read elsewhere, as the tap on a chapter of a site reads it while the
     * server learns of its novel: the reader opening the chapter awaits it rather than reading the site a second time,
     * and reads as usual when it fails. [chapter] makes the text of the chapter from its content.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun expect(id: Long, content: Deferred<String?>, chapter: (String) -> ChapterText) {
        val done = CompletableDeferred<Unit>()
        val claimed = synchronized(prefetches) {
            (chapters[id] == null && id !in prefetches).also { free -> if (free) prefetches[id] = done }
        }

        if (!claimed) return

        content.invokeOnCompletion { failure ->
            val text = if (failure == null) content.getCompleted()?.let(chapter) else null

            text?.let {
                chapters.put(id, it)
                texts.keep(it)
            }

            synchronized(prefetches) { prefetches.remove(id, done) }
            done.complete(Unit)
        }
    }

    /** Fetches a chapter ahead of its opening, unless the memory already holds it; null when it cannot be had. */
    suspend fun prefetch(novelId: Long, id: Long): ChapterText? {
        val done = CompletableDeferred<Unit>()
        val pending = synchronized(prefetches) {
            if (chapters[id] == null) prefetches[id] ?: done.also { prefetches[id] = it } else null
        }

        when {
            pending == null -> Unit
            pending !== done -> pending.await()
            else -> try {
                fetchChapter(novelId, id)
            } finally {
                synchronized(prefetches) { prefetches.remove(id) }
                done.complete(Unit)
            }
        }

        return chapters[id]
    }

    /**
     * Makes a chapter ready before a tap opens it at [percent]: its text and the marks under its paragraphs fetched
     * into the memories the reader opens from, its words shaped and its paragraphs hashed. With [keptOnly], the text
     * is the one the device keeps alone, since Mihon reads no site before the member opens a chapter: a chapter the
     * device keeps no text of only has its marks fetched.
     */
    suspend fun prepare(novelId: Long, id: Long, percent: Int, keptOnly: Boolean = false) = coroutineScope {
        launch { preparation.fetchMarks(id) }

        val chapter = if (keptOnly) {
            (chapters[id] ?: offline.chapter(id) ?: texts.kept(id, null))?.also { chapters.put(id, it) }
        } else {
            prefetch(novelId, id)
        }

        chapter?.let {
            preparation.shapeText(id, it.content, percent)
            preparation.hashText(id, it.content)
        }
    }

    /**
     * Shapes the words of a chapter about to show at [percent], from the paragraph there, off the main thread and
     * without delaying it; a chapter prepared before is not shaped again.
     */
    fun shape(id: Long, content: String, percent: Int) = preparation.shapeText(id, content, percent)
}

/** What the list of its novel says of a chapter: its edition and its address, which its text is read from. */
private suspend fun ChapterRepository.summaryOf(novelId: Long, id: Long): ChapterResponse? =
    cachedChapters(novelId)?.firstOrNull { it.id == id }
        ?: getChapters(novelId).dataOrNull()?.firstOrNull { it.id == id }

/** The last [capacity] entries put or read, the least recent one dropped first. */
internal class RecentEntries<K, V>(capacity: Int) {

    private val entries = object : LinkedHashMap<K, V>(capacity, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
    }

    operator fun get(key: K): V? = synchronized(entries) { entries[key] }

    fun put(key: K, value: V) {
        synchronized(entries) { entries[key] = value }
    }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
