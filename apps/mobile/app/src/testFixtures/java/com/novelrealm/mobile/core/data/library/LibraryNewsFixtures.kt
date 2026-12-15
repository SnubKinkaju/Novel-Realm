package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.LibraryNewsApi
import com.novelrealm.client.model.EditionNewsResponse
import com.novelrealm.client.model.EditionResponse
import com.novelrealm.client.model.LibraryEditionResponse
import com.novelrealm.client.model.LibraryNewsRequest
import com.novelrealm.client.model.LibraryNewsResponse
import com.novelrealm.client.model.NewChapterResponse
import com.novelrealm.client.model.NovelStatus

private const val CAUGHT_UP = 10
private const val RECHECK_SECONDS = 3600L
private const val CHAPTERS_PER_EDITION = 100L

/** The edition id of a novel of the fixtures: ten times its id. */
fun editionIdOf(novelId: Long): Long = novelId * CAUGHT_UP

/** A novel of the library followed through an edition of [source], read up to its tenth and last chapter. */
fun followedEdition(novelId: Long, title: String, source: String = "lumiere"): LibraryEditionResponse =
    LibraryEditionResponse(
        categoryIds = emptyList(),
        edition = EditionResponse(address = "/novels/$novelId", chapterCount = CAUGHT_UP, id = editionIdOf(novelId),
            language = "fr", lastCheckedAt = null, novelId = novelId, source = source),
        latestChapterNumber = CAUGHT_UP,
        novelId = novelId,
        readChapters = CAUGHT_UP.toLong(),
        status = NovelStatus.ONGOING,
        title = title,
        totalChapters = CAUGHT_UP.toLong(),
    )

/** What the server holds of an edition: its chapters [numbered] as new, after the tenth it held. */
fun editionNews(editionId: Long, vararg numbered: Int): EditionNewsResponse = EditionNewsResponse(
    chapterCount = CAUGHT_UP + numbered.size,
    editionId = editionId,
    lastCheckedAt = null,
    latestNumber = (numbered.maxOrNull() ?: CAUGHT_UP).toBigDecimal(),
    newChapters = numbered.map { number ->
        NewChapterResponse(address = "/chapters/$number", chapterNumber = number,
            id = editionId * CHAPTERS_PER_EDITION + number, publishedAt = null, sourceNumber = null,
            title = "Chapter $number")
    },
    recentlyChecked = false,
    truncated = false,
)

/**
 * The news of the server in memory: what it holds of each edition in [news], else nothing new, the chapters after the
 * number the device holds.
 */
class FakeLibraryNewsApi(var library: List<LibraryEditionResponse> = emptyList()) : LibraryNewsApi {
    val news = mutableMapOf<Long, EditionNewsResponse>()
    val checks = mutableListOf<LibraryNewsRequest>()

    override suspend fun check(libraryNewsRequest: LibraryNewsRequest): LibraryNewsResponse {
        checks += libraryNewsRequest

        return LibraryNewsResponse(libraryNewsRequest.editions.map { held ->
            val known = news[held.editionId] ?: editionNews(held.editionId)

            val newer = known.newChapters.filter { it.chapterNumber > (held.latestChapterNumber ?: 0) }

            known.copy(newChapters = newer)
        }, RECHECK_SECONDS)
    }

    override suspend fun editions(): List<LibraryEditionResponse> = library
}
