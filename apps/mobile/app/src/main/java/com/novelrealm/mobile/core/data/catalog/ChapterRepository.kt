package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall

/** The chapters around the one being read: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_CHAPTERS = 3

/** The novels whose chapter list stays in memory, for the reader to open from the page that listed them. */
private const val REMEMBERED_LISTS = 4

/**
 * A downloaded chapter is read from the device first, and the list of a novel falls back to its downloads when the
 * server cannot be reached; an answer that does not decode is not offline, so it keeps its error.
 * The last lists and chapters fetched stay in memory, so that the reader neither downloads a list again nor waits for
 * a chapter fetched ahead.
 */
class ChapterRepository(private val chapterApi: ChapterApi, private val offline: OfflineShelf = OfflineShelf.Empty) {

    private val lists = RecentEntries<Long, List<ChapterResponse>>(REMEMBERED_LISTS)
    private val chapters = RecentEntries<Long, ChapterDetailResponse>(REMEMBERED_CHAPTERS)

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

    /** The memory answers first: a chapter fetched ahead then opens without suspending, in the frame of the tap. */
    suspend fun getChapter(id: Long): ApiResult<ChapterDetailResponse> =
        chapters[id]?.let { ApiResult.Success(it) } ?: fetchChapter(id).also { result ->
            if (result is ApiResult.Success) chapters.put(id, result.data)
        }

    private suspend fun fetchChapter(id: Long): ApiResult<ChapterDetailResponse> =
        offline.chapter(id)?.let { ApiResult.Success(it) } ?: safeApiCall { chapterApi.findById(id) }

    /** Fetches a chapter ahead of its opening, unless the memory already holds it. */
    suspend fun prefetch(id: Long) {
        if (chapters[id] == null) getChapter(id)
    }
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
