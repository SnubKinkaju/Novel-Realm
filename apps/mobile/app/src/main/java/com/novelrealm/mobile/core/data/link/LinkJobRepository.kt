package com.novelrealm.mobile.core.data.link

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import kotlin.time.Instant
import com.novelrealm.mobile.core.database.Link_job as LinkJobRow

/**
 * Why a novel waits for its server ids. The lane takes the most urgent first: a community surface the member opened,
 * then the reader, then a novel added to the library, then the new chapters of a novel linked before.
 */
enum class LinkReason {
    NEW_CHAPTERS,
    LIBRARY,
    READER,
    COMMUNITY,
    ;

    /** The order of the lane, stored in `link_job.reason`: the higher, the sooner. */
    val priority: Long get() = ordinal.toLong()

    /** The reasons the member waits on, which the lane runs at once rather than when the device allows. */
    val expedited: Boolean get() = this == READER || this == COMMUNITY

    companion object {
        fun of(priority: Long): LinkReason = entries.firstOrNull { it.priority == priority } ?: NEW_CHAPTERS
    }
}

/** A novel waiting in the link lane: why, from when, how many times it failed, and since when the server refuses it. */
data class LinkJob(
    val novelId: Long,
    val reason: LinkReason,
    val nextAt: Instant,
    val attempts: Long,
    val refusedAt: Instant?,
    val lastError: String?,
)

/** A failed report: when the novel goes again, why, and since when the server refuses it, if it does. */
data class LinkFailure(val nextAt: Instant, val error: String, val refusedAt: Instant? = null)

/** The novels of the link lane, on this device only: the sync never reads the table. */
class LinkJobRepository(private val handler: DatabaseHandler) {

    /** Asks for [novelId]'s ids by [at]: a novel already waiting keeps the more urgent reason and the earlier time. */
    suspend fun enqueue(novelId: Long, reason: LinkReason, at: Instant) = handler.write {
        database.link_jobQueries.enqueue(novelId, reason.priority, at.toEpochMilliseconds())
    }

    /** The jobs whose time has come, the most urgent first. */
    suspend fun dueJobs(now: Instant, limit: Long): List<LinkJob> = handler.await {
        link_jobQueries.getDueJobs(now.toEpochMilliseconds(), limit).awaitAsList().map { it.toLinkJob() }
    }

    /** When the next job is due, or null when the lane is empty. */
    suspend fun nextAt(): Instant? = handler.await {
        link_jobQueries.getNextAt().awaitAsOne().next_at?.let(Instant::fromEpochMilliseconds)
    }

    suspend fun recordFailure(novelId: Long, failure: LinkFailure) = handler.write {
        val queries = database.link_jobQueries
        val nextAt = failure.nextAt.toEpochMilliseconds()
        val refusedAt = failure.refusedAt

        if (refusedAt == null) {
            queries.recordFailure(nextAt, failure.error, novelId)
        } else {
            queries.recordRefusal(nextAt, refusedAt.toEpochMilliseconds(), failure.error, novelId)
        }
    }

    suspend fun remove(novelId: Long) = handler.write { database.link_jobQueries.remove(novelId) }
}

private fun LinkJobRow.toLinkJob() = LinkJob(
    novelId = novel_id,
    reason = LinkReason.of(reason),
    nextAt = Instant.fromEpochMilliseconds(next_at),
    attempts = attempts,
    refusedAt = refused_at?.let(Instant::fromEpochMilliseconds),
    lastError = last_error,
)
