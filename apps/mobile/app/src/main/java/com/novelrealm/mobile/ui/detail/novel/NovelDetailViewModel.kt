package com.novelrealm.mobile.ui.detail.novel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.catalog.NovelRepository
import com.novelrealm.mobile.ui.detail.selection.ChapterSelectionChange
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

data class NovelDetailRepositories(
    val novel: NovelRepository,
    val chapter: ChapterRepository,
    val reading: ReadingRepositories,
    val library: LibraryRepositories,
)

/**
 * The page of a novel gathers several sources. Only the novel itself is required: when another source fails, its
 * part of the page stays empty.
 */
class NovelDetailViewModel(
    private val novelId: Long,
    private val repositories: NovelDetailRepositories,
) : ViewModel() {

    private val mutableState = MutableStateFlow(NovelDetailUiState())
    val state: StateFlow<NovelDetailUiState> = mutableState.asStateFlow()

    val reading = ReadingProgressActions(novelId, repositories.reading, mutableState, viewModelScope)
    val library = LibraryActions(novelId, repositories.library, mutableState, viewModelScope)

    /** Kept here rather than in a `remember`, which the trip to the reader would reset. */
    private var hasBeenShown = false

    init {
        load()
    }

    /**
     * Called each time the page is composed, the first time included. The first call is skipped, [load] having just
     * fetched what it refreshes; the later ones follow a return from the reader, where progress may have changed.
     */
    fun refreshOnReturn() {
        if (!hasBeenShown) {
            hasBeenShown = true
            return
        }
        viewModelScope.launch { reading.refresh() }
    }

    fun load() {
        mutableState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val chapters = async { fetchChapters() }
            val otherSources = listOf(launch { reading.refresh() }, launch { library.load() })

            when (val detail = repositories.novel.getNovelDetail(novelId)) {
                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = detail.userMessage()) }
                is ApiResult.Success -> {
                    val sortedChapters = chapters.await()
                    otherSources.joinAll()
                    mutableState.update { it.copy(isLoading = false, novel = detail.data, chapters = sortedChapters) }
                }
            }
        }
    }

    fun changeSelection(change: ChapterSelectionChange) {
        mutableState.update { it.copy(selection = it.selection.after(change, it.chapters)) }
    }

    fun toggleSortOrder() {
        mutableState.update { it.copy(ascending = !it.ascending) }
    }

    private suspend fun fetchChapters(): List<ChapterDto> =
        repositories.chapter.getChapters(novelId).dataOrNull().orEmpty().sortedBy { it.chapterNumber }
}
