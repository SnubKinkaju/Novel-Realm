package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** As many chapters as the reader keeps: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_ACTIVITIES = 3

/**
 * The activity of the last chapters, kept in memory as their text is in the chapter repository, so that the marks of
 * a chapter fetched ahead are drawn with its first frame. [call] sends the request. The activity carries the reactions
 * of the member signed in, so the memory forgets it when the session ends.
 */
class PassageActivityMemory internal constructor(
    private val call: suspend (Long) -> ApiResult<ChapterActivityResponse>,
) : SessionScoped {

    private val activities = RecentEntries<Long, ChapterActivityResponse>(REMEMBERED_ACTIVITIES)
    private val openings = mutableMapOf<Long, Deferred<ApiResult<ChapterActivityResponse>>>()

    /** Changes with each session, so that the answer of a request the previous member sent is not kept. */
    @Volatile private var session = 0

    /** Always a new request, whose answer [cached] then gives. */
    suspend fun fetch(chapterId: Long): ApiResult<ChapterActivityResponse> {
        val started = session
        val result = call(chapterId)

        if (result is ApiResult.Success) synchronized(openings) {
            if (started == session) activities.put(chapterId, result.data)
        }

        return result
    }

    /** The activity of a chapter as last fetched or changed in this session, or null. */
    fun cached(chapterId: Long): ChapterActivityResponse? = activities[chapterId]

    /** Replaces the activity the memory holds with what the reader changed, for the next opening of the chapter. */
    fun keep(chapterId: Long, activity: ChapterActivityResponse) {
        if (activities[chapterId] != null) activities.put(chapterId, activity)
    }

    /**
     * Starts fetching the activity of a chapter being opened, in [scope], alongside its text. The panel of the text
     * then takes this request with [opening] instead of sending its own once the text is drawn. A chapter fetched
     * ahead opens on the activity fetched then, as Mihon opens a chapter it preloaded without asking again.
     */
    fun request(chapterId: Long, scope: CoroutineScope): Deferred<ApiResult<ChapterActivityResponse>> =
        synchronized(openings) {
            val running = openings[chapterId]?.takeIf { it.isActive }
            val ahead = activities[chapterId]?.let { CompletableDeferred(ApiResult.Success(it)) }

            running ?: (ahead ?: scope.async { fetch(chapterId) }).also { openings[chapterId] = it }
        }

    /** The request [request] started for this opening, taken once; a new request without one. */
    suspend fun opening(chapterId: Long): ApiResult<ChapterActivityResponse> =
        synchronized(openings) { openings.remove(chapterId) }?.await() ?: fetch(chapterId)

    /** Fetches the activity of a chapter ahead of its opening, unless the memory already holds it. */
    suspend fun prefetch(chapterId: Long) {
        if (activities[chapterId] == null) fetch(chapterId)
    }

    override fun onSessionEnded() {
        synchronized(openings) {
            session++
            activities.clear()
            openings.clear()
        }
    }
}
