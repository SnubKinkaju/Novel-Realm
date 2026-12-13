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
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The chapter being read, its neighbours, and the reading progress the server keeps. The reading preferences come
 * from the same store as Profile › Reading, so that a change made from the reader shows there at once.
 */
class ReaderViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val chapterRepository: ChapterRepository,
    private val progressRepository: ProgressRepository,
    private val favoriteRepository: FavoriteRepository,
    private val preferencesStore: PreferencesStore,
    private val chapterActivity: ChapterActivityRepository,
) : ViewModel() {

    private val reading = MutableStateFlow(ReaderUiState(route = savedStateHandle.readingRoute()))

    val uiState: StateFlow<ReaderUiState> = combine(reading, preferencesStore.state) { state, preferences ->
        state.copy(preferences = preferences.reader)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = reading.value.copy(preferences = preferencesStore.state.value.reader),
    )

    private val progress = ReaderProgress({ reading.value.chapter?.id }, { chapterId, read ->
        reading.update { if (it.chapter?.id == chapterId) it.copy(isRead = read) else it }
    }, progressRepository, ::write, ::notice)

    private val favorites = ReaderFavorites(favoriteRepository, { id, favorite ->
        reading.update { if (it.chapter?.id == id) it.copy(isFavorite = favorite) else it }
    }, ::write, ::notice)

    private val writes = Mutex()
    private var noticeId = 0L
    private var opened: Long? = null
    private var requestedChapter = savedStateHandle.readingChapter(reading.value.route)
    private var load: Job? = null
    private var prepared: Long? = null

    /** The progress and the bookmarks of the novel, which the resume position and the bookmark icon need. */
    private val personalLoaded = CompletableDeferred<Unit>()
    private var personalMissing = false

    init {
        loadChapter(requestedChapter)
        viewModelScope.launch { loadNovel() }
    }

    fun onAction(action: ReaderAction) {
        when (action) {
            ReaderAction.OpenPrevious -> loadChapter(reading.value.previousChapter?.id, ChapterLoad.ADJACENT)
            ReaderAction.OpenNext -> loadChapter(reading.value.nextChapter?.id, ChapterLoad.ADJACENT)
            ReaderAction.Retry -> loadChapter(requestedChapter, ChapterLoad.RETRY)
            is ReaderAction.ScrollPercent -> progress.onScroll(action)
            is ReaderAction.ChapterShown -> shown(action.chapterId)
            ReaderAction.Finish -> progress.recordScroll(FINISHED_PERCENT)
            ReaderAction.ToggleFavorite -> reading.value.chapter?.let {
                favorites.set(it.id, !reading.value.isFavorite)
            }
            is ReaderAction.DismissNotice -> reading.update { state ->
                state.copy(notices = state.notices.filterNot { it.id == action.id })
            }
            is ReaderAction.UpdatePreferences -> preferencesStore.updateReader(action.transform)
            ReaderAction.ResetPreferences -> preferencesStore.resetReader()
            else -> Unit
        }
    }

    private fun notice(message: UiText) {
        val next = ReaderNotice(++noticeId, message)
        reading.update { it.copy(notices = it.notices + next) }
    }

    private suspend fun loadNovel() = coroutineScope {
        launch { loadChapterList(reading.value.route.novelId) }
        loadPersonal()
        personalLoaded.complete(Unit)
    }

    private suspend fun loadPersonal() = coroutineScope {
        val novelId = reading.value.route.novelId
        val savedProgress = async { progressRepository.getNovelProgress(novelId).dataOrNull() }
        val savedFavorites = async { favoriteRepository.getForNovel(novelId).dataOrNull() }
        val entries = savedProgress.await()
        val bookmarks = savedFavorites.await()

        entries?.let { progress.entries = it.associateBy { entry -> entry.chapterId } }
        bookmarks?.let { favorites.ids = it.map { favorite -> favorite.chapterId }.toSet() }
        personalMissing = entries == null || bookmarks == null
    }

    /**
     * A retry fetches again what the first opening missed: the list, and the progress and bookmarks as long as no
     * chapter has shown, since a shown chapter may have changed them locally.
     */
    private fun CoroutineScope.retryNovel(): Job? {
        val state = reading.value

        if (state.chapters.isEmpty()) launch { loadChapterList(state.route.novelId) }

        return if (personalMissing && state.chapter == null) launch { loadPersonal() } else null
    }

    /** The list the novel page just fetched serves, unless it predates the chapter asked for. */
    private suspend fun loadChapterList(novelId: Long) {
        val requested = requestedChapter
        val cached = chapterRepository.cachedChapters(novelId)?.takeIf { list -> list.any { it.id == requested } }
        val loaded = cached ?: chapterRepository.getChapters(novelId).dataOrNull() ?: return

        reading.update { it.withChapters(loaded) }
        prefetchNext()
    }

    private fun loadChapter(chapterId: Long?, kind: ChapterLoad = ChapterLoad.OPEN) {
        if (chapterId == null || (kind == ChapterLoad.RETRY && reading.value.isLoading)) return
        load?.cancel()
        requestedChapter = chapterId
        reading.update { it.loading(adjacent = kind == ChapterLoad.ADJACENT) }

        load = viewModelScope.launch {
            val marks = chapterActivity.requestMarks(chapterId, viewModelScope)
            val personal = if (kind == ChapterLoad.RETRY) retryNovel() else null

            val result = chapterRepository.getChapter(chapterId)
            personalLoaded.await()
            personal?.join()

            if (result is ApiResult.Success) {
                chapterActivity.awaitMarks(chapterId, marks, preferencesStore.state.value.reader)
            }

            when (result) {
                is ApiResult.Success -> showChapter(chapterId, result.data)
                is ApiResult.Error -> reading.update {
                    it.copy(isLoading = false, loadingAdjacent = false, error = result.toUiText(ServerUnavailable))
                }
            }
        }
    }

    private fun showChapter(chapterId: Long, chapter: ChapterDetailResponse) {
        val saved = progress.entries[chapterId]
        val route = savedStateHandle.showReading(chapterId, reading.value.route)
        val percent = route.openingPercent(chapterId, progress.entries)
        // The page composes only the paragraphs on screen: those below come in the next frames, whose words the
        // worker shapes meanwhile. A chapter prepared ahead is already shaped, and is left alone.
        chapterRepository.shape(chapterId, chapter.content, percent)
        progress.beginChapter(chapterId)
        opened = null

        reading.update {
            it.copy(
                route = route,
                isLoading = false,
                loadingAdjacent = false,
                error = null,
                chapter = chapter,
                initialPercent = percent,
                initialPercentCountsText = progress.countsText(chapterId),
                isFavorite = chapterId in favorites.ids,
                isRead = saved?.read == true,
            ).withNeighbours()
        }
    }

    /**
     * As Mihon does, the next chapter is fetched once the current one shows, so that opening it takes no wait; the
     * marks under its paragraphs too, so that they show with its text, and its words shaped, so that its first frame
     * does not shape them.
     */
    private fun prefetchNext() {
        val state = reading.value
        val next = state.nextChapter?.id ?: return

        if (opened != state.chapter?.id || prepared == next) return
        prepared = next
        viewModelScope.launch { chapterRepository.prepare(next, state.route.openingPercent(next, progress.entries)) }
    }

    private fun shown(chapterId: Long) {
        // The page tells again that it shows each time it resumes, as a sheet closes: only a new showing reaches the
        // server.
        val newShowing = opened != chapterId
        // A chapter opened for a comment stays out of the resume: the novel would resume on it rather than where the
        // reader stopped.
        val firstShowing = newShowing && !reading.value.route.visitsComment(chapterId)
        opened = chapterId
        prefetchNext()

        if (!newShowing) return

        write {
            if (firstShowing && progressRepository.open(chapterId) is ApiResult.Error && opened == chapterId) {
                opened = null
            }

            chapterActivity.markRead(chapterId)
        }
    }

    /** A write the reader made goes through even if the reader closes meanwhile, as a position saved on leaving. */
    private fun write(call: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { writes.withLock { call() } }
        }
    }

    private enum class ChapterLoad { OPEN, ADJACENT, RETRY }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                container.prepareReader()
                ReaderViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    chapterRepository = container.chapterRepository,
                    progressRepository = container.progressRepository,
                    favoriteRepository = container.favoriteRepository,
                    preferencesStore = container.preferencesStore,
                    chapterActivity = ChapterActivityRepository(
                        container.notificationRepository,
                        container.passageRepository,
                    ),
                ).apply {
                    viewModelScope.launch {
                        val book = container.novelRepository.cardBook(reading.value.route.novelId)
                        reading.update { it.copy(book = book) }
                    }
                }
            }
        }
    }
}
