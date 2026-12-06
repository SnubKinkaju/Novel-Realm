package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.client.model.ReactToCommentRequest
import com.novelrealm.client.model.ReactToPassageRequest
import com.novelrealm.client.model.ReactorResponse
import com.novelrealm.client.model.VoteOnCommentRequest
import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** As many chapters as the reader keeps: the current one, the next one fetched ahead, and the one just left. */
private const val REMEMBERED_ACTIVITIES = 3

/**
 * The reactions and comments attached to a passage (a block) of a chapter. The activity of every block comes in one
 * call, a chapter often having fifty paragraphs scrolled past in one gesture; a thread loads only when it is opened.
 * The activity of the last chapters stays in memory, as their text does in the chapter repository, so that the marks
 * of a chapter fetched ahead are drawn with its first frame.
 */
class PassageRepository(
    private val passageActivityApi: PassageActivityApi,
    private val passageCommentApi: PassageCommentApi,
) {

    private val activities = RecentEntries<Long, ChapterActivityResponse>(REMEMBERED_ACTIVITIES)
    private val openings = mutableMapOf<Long, Deferred<ApiResult<ChapterActivityResponse>>>()

    /** Always a new request, whose answer [cachedActivity] then gives. */
    suspend fun activity(chapterId: Long): ApiResult<ChapterActivityResponse> =
        safeApiCall { passageActivityApi.activity(chapterId) }.also { result ->
            if (result is ApiResult.Success) activities.put(chapterId, result.data)
        }

    /** The activity of a chapter as last fetched or changed in this session, or null. */
    fun cachedActivity(chapterId: Long): ChapterActivityResponse? = activities[chapterId]

    /** Replaces the activity the memory holds with what the reader changed, for the next opening of the chapter. */
    fun keepActivity(chapterId: Long, activity: ChapterActivityResponse) {
        if (activities[chapterId] != null) activities.put(chapterId, activity)
    }

    /**
     * Starts fetching the activity of a chapter being opened, in [scope], alongside its text. The panel of the text
     * then takes this request with [openingActivity] instead of sending its own once the text is drawn.
     */
    fun requestActivity(chapterId: Long, scope: CoroutineScope): Deferred<ApiResult<ChapterActivityResponse>> =
        synchronized(openings) {
            openings[chapterId]?.takeIf { it.isActive }
                ?: scope.async { activity(chapterId) }.also { openings[chapterId] = it }
        }

    /** The request [requestActivity] started for this opening, taken once; a new request without one. */
    suspend fun openingActivity(chapterId: Long): ApiResult<ChapterActivityResponse> =
        synchronized(openings) { openings.remove(chapterId) }?.await() ?: activity(chapterId)

    /** Fetches the activity of a chapter ahead of its opening, unless the memory already holds it. */
    suspend fun prefetchActivity(chapterId: Long) {
        if (activities[chapterId] == null) activity(chapterId)
    }

    suspend fun thread(chapterId: Long, blockIndex: Int): ApiResult<List<PassageCommentResponse>> =
        safeApiCall { passageCommentApi.thread(chapterId, blockIndex) }

    suspend fun comment(chapterId: Long, request: CreatePassageCommentRequest): ApiResult<PassageCommentResponse> =
        safeApiCall { passageCommentApi.comment(chapterId, request) }

    /** Adds or removes the emoji on the block: the server decides which from the current state. */
    suspend fun react(chapterId: Long, blockIndex: Int, emoji: String): ApiResult<PassageReactionResponse> =
        safeApiCall { passageActivityApi.react(chapterId, ReactToPassageRequest(blockIndex, emoji)) }

    suspend fun reactToComment(annotationId: Long, emoji: String): ApiResult<CommentReactionsResponse> =
        safeApiCall { passageCommentApi.reactToComment(annotationId, ReactToCommentRequest(emoji)) }

    /** Who put which emoji on the comment of a passage, newest first. */
    suspend fun commentReactors(annotationId: Long): ApiResult<List<ReactorResponse>> =
        safeApiCall { passageCommentApi.commentReactors(annotationId) }

    suspend fun voteComment(annotationId: Long, value: Int): ApiResult<CommentVotesResponse> =
        safeApiCall { passageCommentApi.voteOnComment(annotationId, VoteOnCommentRequest(value)) }

    suspend fun delete(annotationId: Long): ApiResult<Unit> = safeApiCall { passageCommentApi.delete(annotationId) }

    companion object {
        /** Must stay equal to the API's `MAX_BODY_LENGTH` of a passage comment. */
        const val MAX_BODY_LENGTH = 1_000
    }
}
