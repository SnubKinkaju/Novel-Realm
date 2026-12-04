package com.novelrealm.mobile.ui.reader.chapter.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderRepositories(
    val chapters: ChapterRepository,
    val progress: ProgressRepository,
    val favorites: FavoriteRepository,
    /** Outlives the ViewModel, so that a position saved while the reader closes still reaches the server. */
    val writeScope: CoroutineScope,
)

class ReaderViewModel(
    private val repositories: ReaderRepositories,
    private val novelId: Long,
    initialChapterId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var progressByChapter: Map<Long, ChapterProgressDto> = emptyMap()
    private var favoriteIds: Set<Long> = emptySet()
    private var lastSavedPercent = NO_SAVED_PERCENT

    init {
        viewModelScope.launch {
            loadNovel()
            loadChapter(initialChapterId)
        }
    }

    fun openPrevious() {
        _state.value.previousChapter?.let { loadChapter(it.id) }
    }

    fun openNext() {
        _state.value.nextChapter?.let { loadChapter(it.id) }
    }

    /** Receives the reading percentage, debounced by the screen. */
    fun onScrollPercent(percent: Int) {
        val chapter = _state.value.chapter ?: return

        if (isChapterFinished(percent) && !_state.value.isRead) markRead(chapter.id, percent)
        if (shouldSavePosition(percent, lastSavedPercent)) savePosition(chapter.id, percent)
    }

    fun toggleFavorite() {
        val chapter = _state.value.chapter ?: return
        val wasFavorite = _state.value.isFavorite

        _state.update { it.copy(isFavorite = !wasFavorite) }
        favoriteIds = if (wasFavorite) favoriteIds - chapter.id else favoriteIds + chapter.id
        repositories.writeScope.launch {
            if (wasFavorite) repositories.favorites.remove(chapter.id) else repositories.favorites.add(chapter.id)
        }
    }

    private suspend fun loadNovel() = coroutineScope {
        val chapters = async { repositories.chapters.getChapters(novelId) }
        val progress = async { repositories.progress.getNovelProgress(novelId) }
        val favorites = async { repositories.favorites.getForNovel(novelId) }

        chapters.await().dataOrNull()?.let { loaded ->
            _state.update { it.copy(chapters = loaded.sortedBy { chapter -> chapter.chapterNumber }) }
        }
        progress.await().dataOrNull()?.let { entries ->
            progressByChapter = entries.associateBy { it.chapterId }
        }
        favorites.await().dataOrNull()?.let { entries ->
            favoriteIds = entries.map { it.chapterId }.toSet()
        }
    }

    private fun loadChapter(chapterId: Long) {
        lastSavedPercent = NO_SAVED_PERCENT
        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            when (val result = repositories.chapters.getChapter(chapterId)) {
                is ApiResult.Success -> showChapter(chapterId, result.data)
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    private fun showChapter(chapterId: Long, chapter: ChapterDetailDto) {
        val progress = progressByChapter[chapterId]
        val chapters = _state.value.chapters
        // Without the chapter list both neighbours stay null, which disables the arrows and the swipe.
        val index = chapters.indexOfFirst { it.id == chapterId }.takeIf { it >= 0 }

        _state.update {
            it.copy(
                isLoading = false,
                chapter = chapter,
                initialPercent = resumePercent(progress),
                isFavorite = chapterId in favoriteIds,
                isRead = progress?.read == true,
                previousChapter = index?.let { position -> chapters.getOrNull(position - 1) },
                nextChapter = index?.let { position -> chapters.getOrNull(position + 1) },
            )
        }
    }

    private fun markRead(chapterId: Long, percent: Int) {
        _state.update { it.copy(isRead = true) }
        recordProgress(chapterId) { it.copy(read = true, scrollPosition = percent) }
        repositories.writeScope.launch { repositories.progress.markRead(chapterId, true) }
    }

    private fun savePosition(chapterId: Long, percent: Int) {
        lastSavedPercent = percent
        recordProgress(chapterId) { it.copy(scrollPosition = percent) }
        repositories.writeScope.launch { repositories.progress.savePosition(chapterId, percent) }
    }

    private fun recordProgress(chapterId: Long, change: (ChapterProgressDto) -> ChapterProgressDto) {
        val current = progressByChapter[chapterId] ?: ChapterProgressDto(chapterId = chapterId)
        progressByChapter = progressByChapter + (chapterId to change(current))
    }
}
