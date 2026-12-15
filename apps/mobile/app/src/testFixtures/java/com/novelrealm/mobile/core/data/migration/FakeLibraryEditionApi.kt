package com.novelrealm.mobile.core.data.migration

import com.novelrealm.client.api.LibraryEditionApi
import com.novelrealm.client.model.EditionResponse
import com.novelrealm.client.model.LibraryEditionMoveRequest
import com.novelrealm.client.model.LibraryEditionMoveResponse
import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.client.model.LibraryReadingResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.ReadingStatus

private const val CREATED_AT = "2026-12-01T10:00:00Z"

/**
 * A [LibraryEditionApi] over the [entries] of a library: the list answers them, the reading of a novel answers its
 * entry with no chapter read unless [onReading] says otherwise, and each move is recorded in [moves] then answered
 * through [onMove].
 */
class FakeLibraryEditionApi(var entries: List<LibraryNovelEditionResponse> = emptyList()) : LibraryEditionApi {

    val moves = mutableListOf<Pair<Long, LibraryEditionMoveRequest>>()

    var onList: suspend () -> List<LibraryNovelEditionResponse> = { entries }
    var onReading: suspend (Long) -> LibraryReadingResponse = { novelId ->
        val entry = entries.first { it.novel.id == novelId }

        LibraryReadingResponse(chapterCount = 0, chapters = emptyList(), edition = entry.edition, latestNumber = null,
            novelId = novelId)
    }
    var onMove: suspend (Long, LibraryEditionMoveRequest) -> LibraryEditionMoveResponse = { novelId, request ->
        LibraryEditionMoveResponse(addedAt = CREATED_AT, editionId = request.toEditionId, novelId = novelId,
            status = ReadingStatus.READING)
    }

    override suspend fun list(): List<LibraryNovelEditionResponse> = onList()

    override suspend fun reading(novelId: Long): LibraryReadingResponse = onReading(novelId)

    override suspend fun move(novelId: Long, libraryEditionMoveRequest: LibraryEditionMoveRequest):
        LibraryEditionMoveResponse {
        moves += novelId to libraryEditionMoveRequest

        return onMove(novelId, libraryEditionMoveRequest)
    }
}

/** An entry of the library: the novel [novelId] titled [title], followed through its edition of the site [siteKey]. */
fun libraryEdition(novelId: Long, title: String, siteKey: String, address: String = "/novels/$novelId"):
    LibraryNovelEditionResponse = LibraryNovelEditionResponse(
    edition = EditionResponse(address = address, chapterCount = null, id = novelId * 10, language = "en",
        lastCheckedAt = null, novelId = novelId, source = siteKey),
    novel = NovelResponse(author = "", coverImageUrl = null, createdAt = CREATED_AT, description = "", id = novelId,
        status = NovelStatus.ONGOING, title = title),
)
