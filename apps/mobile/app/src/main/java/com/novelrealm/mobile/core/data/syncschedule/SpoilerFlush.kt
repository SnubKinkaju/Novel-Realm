package com.novelrealm.mobile.core.data.syncschedule

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * The calls of the community whose answer the server veils by the member's reading progress, or which it checks
 * against it: the comments, passages, quotes and activity of a chapter, the feed and its posts, the notifications,
 * the reviews. A chapter just finished then unveils what it should, and the anchor of a post on it is accepted.
 */
private val GATED = listOf(
    Regex("^/api/chapters/[^/]+/(comments|passages|quotes|activity)(/.*)?$"),
    Regex("^/api/social/(feed|posts|notifications|composer)(/.*)?$"),
    Regex("^/api/notifications(/[0-9]+)?$"),
    Regex("^/api/novels/[^/]+/(reviews|comment-counts)(/.*)?$"),
    Regex("^/api/members/[^/]+/(comments|posts)(/.*)?$"),
)

/** Whether the server gates the call to [path] on the member's reading progress. */
fun isSpoilerGated(path: String): Boolean = GATED.any { it.matches(path) }

/**
 * Before a call the server gates on the reading progress, the changes waiting reach it first, within the budget of
 * [SYNC_FLUSH_BUDGET]: [flush] returns at the latest then, and the call goes on whatever became of it. OkHttp runs the
 * interceptors on its own threads, never on the main one, which this one waits on.
 */
class SpoilerFlush(private val flush: suspend () -> Unit) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (isSpoilerGated(request.url.encodedPath)) runBlocking { flush() }

        return chain.proceed(request)
    }
}
