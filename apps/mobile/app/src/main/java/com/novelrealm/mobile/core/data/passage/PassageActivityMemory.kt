package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** As many chapters as the reader keeps: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_ACTIVITIES = 3

/**
 * The activity of the last chapters, kept in memory as their text is in the chapter repository, so that the marks of
 * a chapter fetched ahead are drawn with its first frame. [call] sends the request.
 */
class PassageActivityMemory internal constructor(
    private val call: suspend (Long) -> ApiResult<ChapterActivityResponse>,
) {

    private val activities = RecentEntries<Long, ChapterActivityResponse>(REMEMBERED_ACTIVITIES)
    private val openings = mutableMapOf<Long, Deferred<ApiResult<ChapterActivityResponse>>>()

    /** Always a new request, whose answer [cached] then gives. */
    suspend fun fetch(chapterId: Long): ApiResult<ChapterActivityResponse> =
        call(chapterId).also { result ->
            if (result is ApiResult.Success) activities.put(chapterId, result.data)
        }

    /** The activity of a chapter as last fetched or changed in this session, or null. */
    fun cached(chapterId: Long): ChapterActivityResponse? = activities[chapterId]

    /** Replaces the activity the memory holds with what the reader changed, for the next opening of the chapter. */
    fun keep(chapterId: Long, activity: ChapterActivityResponse) {
        if (activities[chapterId] != null) activities.put(chapterId, activity)
    }

    /**
     * Starts fetching the activity of a chapter being opened, in [scope], alongside its text. The panel of the text
     * then takes this request with [opening] instead of sending its own once the text is drawn.
     */
    fun request(chapterId: Long, scope: CoroutineScope): Deferred<ApiResult<ChapterActivityResponse>> =
        synchronized(openings) {
            openings[chapterId]?.takeIf { it.isActive }
                ?: scope.async { fetch(chapterId) }.also { openings[chapterId] = it }
        }

    /** The request [request] started for this opening, taken once; a new request without one. */
    suspend fun opening(chapterId: Long): ApiResult<ChapterActivityResponse> =
        synchronized(openings) { openings.remove(chapterId) }?.await() ?: fetch(chapterId)

    /** Fetches the activity of a chapter ahead of its opening, unless the memory already holds it. */
    suspend fun prefetch(chapterId: Long) {
        if (activities[chapterId] == null) fetch(chapterId)
    }
}
