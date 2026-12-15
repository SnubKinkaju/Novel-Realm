package com.novelrealm.mobile.core.sitenetwork.ratelimit

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private const val MILLIS_PER_SECOND = 1_000L
private const val LONGEST_RETRY_AFTER_SECONDS = 86_400L

/**
 * The pause a `Retry-After` header asks for, in milliseconds from [nowMillis] (the wall clock): a number of seconds or
 * an HTTP date. Null when the header is absent or reads as neither.
 */
internal fun retryAfterMillis(header: String?, nowMillis: Long): Long? {
    val value = header?.trim().orEmpty()
    val seconds = value.toLongOrNull()
    val date = if (seconds == null) httpDateMillis(value) else null

    return when {
        seconds != null -> seconds.coerceIn(0L, LONGEST_RETRY_AFTER_SECONDS) * MILLIS_PER_SECOND
        date != null -> (date - nowMillis).coerceAtLeast(0L)
        else -> null
    }
}

private fun httpDateMillis(value: String): Long? =
    runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        .getOrNull()
