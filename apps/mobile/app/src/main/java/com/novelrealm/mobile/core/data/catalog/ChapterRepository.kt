package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The chapters around the one being read: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_CHAPTERS = 3

/** The novels whose chapter list stays in memory, for the reader to open from the page that listed them. */
private const val REMEMBERED_LISTS = 4

/**
 * What makes a chapter ready to open beyond its text: the marks under its paragraphs fetched, and its words shaped
 * with the reader's type, off the main thread. The container gives the repository the one the app runs.
 */
interface ChapterPreparation {
    suspend fun fetchMarks(chapterId: Long)

    /** Shapes the words of [content], from the paragraph at [percent] of the text, where the reader opens it. */
    fun shapeText(chapterId: Long, content: String, percent: Int)

    object None : ChapterPreparation {
        override suspend fun fetchMarks(chapterId: Long) = Unit

        override fun shapeText(chapterId: Long, content: String, percent: Int) = Unit
    }
}

/**
 * A downloaded chapter is read from the device first, and the list of a novel falls back to its downloads when the
 * server cannot be reached; an answer that does not decode is not offline, so it keeps its error.
 * The last lists and chapters fetched stay in memory, so that the reader neither downloads a list again nor waits for
 * a chapter fetched ahead.
 */
class ChapterRepository(
    private val chapterApi: ChapterApi,
    private val offline: OfflineShelf = OfflineShelf.Empty,
    private val preparation: ChapterPreparation = ChapterPreparation.None,
) {

    private val lists = RecentEntries<Long, List<ChapterResponse>>(REMEMBERED_LISTS)
    private val chapters = RecentEntries<Long, ChapterDetailResponse>(REMEMBERED_CHAPTERS)

    /** The chapters being fetched ahead, each done once its answer is in [chapters] or failed. */
    private val prefetches = mutableMapOf<Long, CompletableDeferred<Unit>>()

    /** The chapters of a novel, without their content. */
    suspend fun getChapters(novelId: Long): ApiResult<List<ChapterResponse>> =
        when (val result = safeApiCall { chapterApi.findAllByNovel(novelId) }) {
            is ApiResult.Success -> result.also { lists.put(novelId, it.data) }
            is ApiResult.Error -> offline.chapters(novelId).takeIf { result.isConnectionFailure && it.isNotEmpty() }
                ?.let { ApiResult.Success(it) } ?: result
        }

    /** The list of the novel as it was last fetched in this session, or null when it was not. */
    fun cachedChapters(novelId: Long): List<ChapterResponse>? = lists[novelId]

    /** Null distinguishes a failed chapter list from a novel with no chapters. */
    suspend fun orderedChapters(novelId: Long): List<ChapterResponse>? = getChapters(novelId).dataOrNull()?.inOrder()

    /** [cachedChapters] in the order of [orderedChapters]. */
    fun cachedOrderedChapters(novelId: Long): List<ChapterResponse>? = lists[novelId]?.inOrder()

    /**
     * The memory answers first: a chapter fetched ahead then opens without suspending, in the frame of the tap. A
     * chapter still being fetched ahead is awaited rather than asked for a second time.
     */
    suspend fun getChapter(id: Long): ApiResult<ChapterDetailResponse> {
        chapters[id]?.let { return ApiResult.Success(it) }
        synchronized(prefetches) { prefetches[id] }?.await()

        return chapters[id]?.let { ApiResult.Success(it) } ?: fetchChapter(id)
    }

    private suspend fun fetchChapter(id: Long): ApiResult<ChapterDetailResponse> =
        (offline.chapter(id)?.let { ApiResult.Success(it) } ?: safeApiCall { chapterApi.findById(id) }).also { result ->
            if (result is ApiResult.Success) chapters.put(id, result.data)
        }

    /** Fetches a chapter ahead of its opening, unless the memory already holds it; null when it cannot be had. */
    suspend fun prefetch(id: Long): ChapterDetailResponse? {
        val done = CompletableDeferred<Unit>()
        val pending = synchronized(prefetches) {
            if (chapters[id] == null) prefetches[id] ?: done.also { prefetches[id] = it } else null
        }

        when {
            pending == null -> Unit
            pending !== done -> pending.await()
            else -> try {
                fetchChapter(id)
            } finally {
                synchronized(prefetches) { prefetches.remove(id) }
                done.complete(Unit)
            }
        }

        return chapters[id]
    }

    /**
     * Makes a chapter ready before a tap opens it at [percent]: its text and the marks under its paragraphs fetched
     * into the memories the reader opens from, its words shaped.
     */
    suspend fun prepare(id: Long, percent: Int) = coroutineScope {
        launch { preparation.fetchMarks(id) }
        prefetch(id)?.let { chapter -> preparation.shapeText(id, chapter.content, percent) }
    }

    /**
     * Shapes the words of a chapter about to show at [percent], from the paragraph there, off the main thread and
     * without delaying it; a chapter prepared before is not shaped again.
     */
    fun shape(id: Long, content: String, percent: Int) = preparation.shapeText(id, content, percent)
}

private fun List<ChapterResponse>.inOrder(): List<ChapterResponse> =
    sortedWith(compareBy<ChapterResponse> { it.chapterNumber }.thenBy { it.id })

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
