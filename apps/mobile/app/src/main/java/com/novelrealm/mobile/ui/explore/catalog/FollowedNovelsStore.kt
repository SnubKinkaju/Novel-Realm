package com.novelrealm.mobile.ui.explore.catalog

import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FollowedNovelsStore(
    private val libraryRepository: LibraryRepository,
    private val scope: CoroutineScope,
) {

    private val mutableIds = MutableStateFlow(emptySet<Long>())
    val ids: StateFlow<Set<Long>> = mutableIds.asStateFlow()

    private var screenShown = false

    fun refresh() {
        scope.launch {
            val library = libraryRepository.getLibrary()
            if (library is ApiResult.Success) {
                mutableIds.value = library.data.map { it.novel.id }.toSet()
            }
        }
    }

    /**
     * A novel followed from its page must show followed back on the tab. The screen calls this each time it enters
     * the composition: the first time, the initial [refresh] has just run, and a second request would be wasted.
     */
    fun refreshOnReturn() {
        if (screenShown) refresh()
        screenShown = true
    }

    /**
     * The heart fills at once, a round trip before it would be felt on every tap; a failure reloads the server's
     * truth. The server files a novel followed from a card under `PLAN_TO_READ`.
     */
    fun toggle(novelId: Long) {
        val wasFollowed = novelId in mutableIds.value
        mutableIds.update { ids -> if (wasFollowed) ids - novelId else ids + novelId }
        scope.launch {
            val result = if (wasFollowed) libraryRepository.remove(novelId) else libraryRepository.add(novelId)
            if (result is ApiResult.Error) refresh()
        }
    }
}
