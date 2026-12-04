package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The ids of the novels in the reader's library, for the hearts of the catalogue. */
class FollowedNovelsStore(private val libraryRepository: LibraryRepository) {

    private val mutableIds = MutableStateFlow(emptySet<Long>())
    val ids: StateFlow<Set<Long>> = mutableIds.asStateFlow()

    suspend fun refresh() {
        val library = libraryRepository.getLibrary()

        if (library is ApiResult.Success) {
            mutableIds.value = library.data.map { it.novel.id }.toSet()
        }
    }

    /**
     * The heart fills at once, a round trip before it would be felt on every tap; a failure reloads the server's
     * truth. The server files a novel followed from a card under `PLAN_TO_READ`.
     */
    suspend fun toggle(novelId: Long) {
        val wasFollowed = novelId in mutableIds.value
        mutableIds.update { ids -> if (wasFollowed) ids - novelId else ids + novelId }

        val result = if (wasFollowed) libraryRepository.remove(novelId) else libraryRepository.add(novelId)

        if (result is ApiResult.Error) refresh()
    }
}
