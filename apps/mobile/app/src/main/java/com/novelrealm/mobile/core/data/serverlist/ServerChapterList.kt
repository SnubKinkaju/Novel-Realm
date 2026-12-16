package com.novelrealm.mobile.core.data.serverlist

import com.novelrealm.client.api.EditionChapterApi
import com.novelrealm.client.model.EditionAfterRequest
import com.novelrealm.client.model.EditionChapterResponse
import com.novelrealm.client.model.EditionChaptersRequest
import com.novelrealm.mobile.core.data.chaptersync.InsertServerChapters
import com.novelrealm.mobile.core.data.chaptersync.ServerChapter
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlin.time.Instant

/** An edition of the server, and the newest of its chapters the phone knows, from which its list goes on. */
data class EditionCursor(val novelId: Long, val editionId: Long, val afterChapterId: Long? = null)

/**
 * The chapters the server lists for an edition (`POST /api/editions/chapters`), written as they come through
 * [InsertServerChapters]: the rows the phone lacks become provisional until the site's complete list names them, and
 * those it has learn their server id. A long list comes in pages, each written before the next is asked.
 */
class ServerChapterList(private val api: EditionChapterApi, private val insert: InsertServerChapters) {

    /**
     * Writes the edition's chapters after the cursor, at most [pages] pages of them, and returns how many it wrote;
     * null when the server could not be reached or refused.
     */
    suspend fun fetch(cursor: EditionCursor, pages: Int = MAX_PAGES): Int? {
        var written: Int? = null
        var asked = 1
        var page = page(cursor.editionId, cursor.afterChapterId)

        while (page != null) {
            insert.await(cursor.novelId, page.chapters.map(EditionChapterResponse::toServerChapter))
            written = (written ?: 0) + page.chapters.size

            val after = page.chapters.maxOfOrNull { it.id }
            val goesOn = page.more && after != null && asked < pages

            asked++
            page = if (goesOn) page(cursor.editionId, after) else null
        }

        return written
    }

    private suspend fun page(editionId: Long, after: Long?): EditionPage? {
        val request = EditionChaptersRequest(listOf(EditionAfterRequest(editionId, after)))
        val answer = safeApiCall { api.chaptersAfter(request) }
        val edition = (answer as? ApiResult.Success)?.data?.firstOrNull { it.editionId == editionId }

        return when {
            answer !is ApiResult.Success -> null
            edition == null -> EditionPage(emptyList(), false)
            else -> EditionPage(edition.chapters, edition.more)
        }
    }

    private companion object {
        /** A first list stops there: past it, the site's own list completes the rest. */
        const val MAX_PAGES = 20
    }
}

private class EditionPage(val chapters: List<EditionChapterResponse>, val more: Boolean)

internal fun EditionChapterResponse.toServerChapter() = ServerChapter(
    url = address,
    name = name,
    number = number?.toDouble(),
    serverChapterId = id,
    ordinal = ordinal.toLong(),
    reportedAt = Instant.parse(reportedAt),
    publishedAt = publishedAt?.let(Instant::parse),
)
