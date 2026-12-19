package com.novelrealm.mobile.core.data.submission

import com.novelrealm.mobile.core.network.ApiResult
import java.util.UUID

/**
 * One key per unacknowledged draft in this composer. A retry sends the same key even after a refresh, while new
 * words, attachments or a new message after success start a separate submission. Drafts coexist by target.
 */
internal class SubmissionKeys<R : Any> {
    private val pending = mutableMapOf<Long?, Pair<R, String>>()

    fun isRetry(request: R, slot: Long?): Boolean = pending[slot]?.first == request

    suspend fun <T> send(request: R, slot: Long?, submit: suspend (String) -> ApiResult<T>): ApiResult<T> {
        val key = pending[slot]?.takeIf { it.first == request }?.second ?: UUID.randomUUID().toString()
        pending[slot] = request to key

        val result = submit(key)

        if (result.settlesSubmission) pending.remove(slot)

        return result
    }
}

/** A terminal reply leaves the draft visible. A new tap then represents a new submission, never an automatic retry. */
internal val ApiResult<*>.settlesSubmission: Boolean
    get() = this is ApiResult.Success || this is ApiResult.Error &&
        (reason == "RESOURCE_GONE" || reason == "REQUEST_CONFLICT")
