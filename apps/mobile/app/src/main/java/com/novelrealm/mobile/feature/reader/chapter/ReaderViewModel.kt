package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The chapter being read, its neighbours, and the reading progress the server keeps. The reading preferences come
 * from the same store as Profile › Reading, so that a change made from the reader shows there at once.
 */
class ReaderViewModel(
    savedStateHandle: SavedStateHandle,
    private val chapterRepository: ChapterRepository,
    private val progressRepository: ProgressRepository,
    private val favoriteRepository: FavoriteRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val reading = MutableStateFlow(ReaderUiState(route = savedStateHandle.readerRoute()))

    val uiState: StateFlow<ReaderUiState> = combine(reading, preferencesStore.state) { state, preferences ->
        state.copy(preferences = preferences.reader)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = reading.value.copy(preferences = preferencesStore.state.value.reader),
    )

    private var progressByChapter: Map<Long, ChapterProgress> = emptyMap()
    private var favoriteIds: Set<Long> = emptySet()
    private var lastSavedPercent = NO_SAVED_PERCENT

    init {
        viewModelScope.launch {
            loadNovel()
            loadChapter(reading.value.route.chapterId)
        }
    }

    fun onAction(action: ReaderAction) {
        when (action) {
            ReaderAction.OpenPrevious -> reading.value.previousChapter?.let { loadChapter(it.id) }
            ReaderAction.OpenNext -> reading.value.nextChapter?.let { loadChapter(it.id) }
            is ReaderAction.ScrollPercent -> recordScroll(action.percent)
            ReaderAction.ToggleFavorite -> toggleFavorite()
            is ReaderAction.UpdatePreferences -> preferencesStore.updateReader(action.transform)
            ReaderAction.ResetPreferences -> preferencesStore.resetReader()
            // The screen handles the rest: navigation, the settings sheet, the scroll and the quote.
            ReaderAction.Back, is ReaderAction.OpenUser, ReaderAction.ToggleSettings, ReaderAction.CloseSettings,
            is ReaderAction.Seek, is ReaderAction.Quote,
            -> Unit
        }
    }

    private fun recordScroll(percent: Int) {
        val chapter = reading.value.chapter ?: return

        if (isChapterFinished(percent) && !reading.value.isRead) markRead(chapter.id, percent)

        if (shouldSavePosition(percent, lastSavedPercent)) savePosition(chapter.id, percent)
    }

    private fun toggleFavorite() {
        val chapter = reading.value.chapter ?: return
        val wasFavorite = reading.value.isFavorite

        reading.update { it.copy(isFavorite = !wasFavorite) }
        favoriteIds = if (wasFavorite) favoriteIds - chapter.id else favoriteIds + chapter.id
        write { if (wasFavorite) favoriteRepository.remove(chapter.id) else favoriteRepository.add(chapter.id) }
    }

    private suspend fun loadNovel() = coroutineScope {
        val novelId = reading.value.route.novelId
        val chapters = async { chapterRepository.getChapters(novelId) }
        val progress = async { progressRepository.getNovelProgress(novelId) }
        val favorites = async { favoriteRepository.getForNovel(novelId) }

        chapters.await().dataOrNull()?.let { loaded ->
            reading.update { it.copy(chapters = loaded.sortedBy { chapter -> chapter.chapterNumber }) }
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
        reading.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            when (val result = chapterRepository.getChapter(chapterId)) {
                is ApiResult.Success -> showChapter(chapterId, result.data)
                is ApiResult.Error -> reading.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    private fun showChapter(chapterId: Long, chapter: ChapterDetailResponse) {
        val progress = progressByChapter[chapterId]
        val chapters = reading.value.chapters
        // Without the chapter list both neighbours stay null, which disables the arrows and the swipe.
        val index = chapters.indexOfFirst { it.id == chapterId }.takeIf { it >= 0 }

        reading.update {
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
        reading.update { it.copy(isRead = true) }
        recordProgress(chapterId) { it.copy(read = true, scrollPosition = percent) }
        write { progressRepository.markRead(chapterId, true) }
    }

    private fun savePosition(chapterId: Long, percent: Int) {
        lastSavedPercent = percent
        recordProgress(chapterId) { it.copy(scrollPosition = percent) }
        write { progressRepository.savePosition(chapterId, percent) }
    }

    private fun recordProgress(chapterId: Long, change: (ChapterProgress) -> ChapterProgress) {
        val current = progressByChapter[chapterId] ?: ChapterProgress(chapterId = chapterId)
        progressByChapter = progressByChapter + (chapterId to change(current))
    }

    /** A write the reader made goes through even if the reader closes meanwhile, as a position saved on leaving. */
    private fun write(call: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { call() } }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ReaderViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    chapterRepository = container.chapterRepository,
                    progressRepository = container.progressRepository,
                    favoriteRepository = container.favoriteRepository,
                    preferencesStore = container.preferencesStore,
                )
            }
        }
    }
}
