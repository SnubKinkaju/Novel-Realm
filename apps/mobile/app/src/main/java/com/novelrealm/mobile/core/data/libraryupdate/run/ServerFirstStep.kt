package com.novelrealm.mobile.core.data.libraryupdate.run

import com.novelrealm.client.model.EditionAfterRequest
import com.novelrealm.client.model.EditionChaptersRequest
import com.novelrealm.client.model.EditionChaptersResponse
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptersync.ServerChapter
import com.novelrealm.mobile.core.data.serverlist.EditionCursor
import com.novelrealm.mobile.core.data.serverlist.toServerChapter
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.withTimeoutOrNull

/** The server's editions this step can never ask for in one call. */
private const val EDITIONS_PER_CALL = 200

/** What the server step reads and writes: the editions to ask for, the call, and the insert of what it answers. */
class ServerStepParts(
    val requestSync: () -> Unit,
    val cursors: suspend () -> List<EditionCursor>,
    val chaptersAfter: suspend (EditionChaptersRequest) -> List<EditionChaptersResponse>?,
    val insert: suspend (Long, List<ServerChapter>) -> List<Chapter>,
)

/**
 * What the step brought: the chapters it announced per novel, how many editions it asked for, how long it took, and
 * whether the server answered within the budget.
 */
data class ServerStepResult(
    val announced: Map<Long, List<Chapter>>,
    val editions: Int,
    val elapsed: Duration,
    val answered: Boolean,
)

/**
 * The server step of the periodic library update, when a member is signed in: the dirty rows are pushed, then the
 * chapters the server knows after the newest each linked library novel was told of are asked in one call, within a
 * budget of two seconds. It runs beside the per-source loop, which never waits for it; what arrives is inserted and
 * announced like a site's chapters, before or after the site of that novel was checked. No site check is skipped.
 */
class ServerFirstStep(
    private val parts: ServerStepParts,
    private val budget: Duration = BUDGET,
    private val time: TimeSource = TimeSource.Monotonic,
) {

    suspend fun run(): ServerStepResult {
        val start = time.markNow()

        parts.requestSync()

        val cursors = parts.cursors()
        val byEdition = cursors.associateBy { it.editionId }
        val announced = mutableMapOf<Long, List<Chapter>>()
        val answered = withTimeoutOrNull(budget) {
            cursors.chunked(EDITIONS_PER_CALL).all { chunk -> ask(chunk, byEdition, announced) }
        } == true

        return ServerStepResult(announced.toMap(), cursors.size, start.elapsedNow(), answered)
    }

    private suspend fun ask(chunk: List<EditionCursor>, byEdition: Map<Long, EditionCursor>,
        announced: MutableMap<Long, List<Chapter>>): Boolean {
        val request = EditionChaptersRequest(chunk.map { EditionAfterRequest(it.editionId, it.afterChapterId) })
        val editions = parts.chaptersAfter(request) ?: return false

        editions.forEach { edition ->
            val novelId = byEdition[edition.editionId]?.novelId ?: return@forEach
            val fresh = parts.insert(novelId, edition.chapters.map { it.toServerChapter() })

            if (fresh.isNotEmpty()) announced[novelId] = fresh
        }

        return true
    }

    private companion object {
        val BUDGET = 2.seconds
    }
}
