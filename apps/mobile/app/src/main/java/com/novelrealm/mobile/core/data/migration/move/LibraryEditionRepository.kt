package com.novelrealm.mobile.core.data.migration.move

import com.novelrealm.client.api.LibraryEditionApi
import com.novelrealm.client.model.LibraryEditionMoveRequest
import com.novelrealm.client.model.LibraryEditionMoveResponse
import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.client.model.LibraryReadingResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * The editions the novels of the library are followed through, what the member read in one, and the move of an entry
 * to another edition, whose outcome the novels of the library in memory follow.
 */
class LibraryEditionRepository(private val api: LibraryEditionApi, private val membership: LibraryMembership) {

    suspend fun editions(): ApiResult<List<LibraryNovelEditionResponse>> = safeApiCall { api.list() }

    suspend fun reading(novelId: Long): ApiResult<LibraryReadingResponse> = safeApiCall { api.reading(novelId) }

    suspend fun move(novelId: Long, request: LibraryEditionMoveRequest): ApiResult<LibraryEditionMoveResponse> {
        val result = safeApiCall { api.move(novelId, request) }

        if (result is ApiResult.Success && result.data.novelId != novelId) {
            membership.added(result.data.novelId)

            if (!request.keepOldEntry) membership.removed(listOf(novelId))
        }

        return result
    }
}
